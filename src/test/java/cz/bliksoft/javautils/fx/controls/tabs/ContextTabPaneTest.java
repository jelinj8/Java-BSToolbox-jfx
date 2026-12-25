package cz.bliksoft.javautils.fx.controls.tabs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import cz.bliksoft.javautils.app.ui.actions.interfaces.IClose;
import cz.bliksoft.javautils.app.ui.builder.UIComposer;
import cz.bliksoft.javautils.app.ui.builder.UIFragment;
import cz.bliksoft.javautils.app.ui.interfaces.IHintProvider;
import cz.bliksoft.javautils.app.ui.interfaces.IIconSpecPropertyProvider;
import cz.bliksoft.javautils.app.ui.interfaces.IStackedComponent;
import cz.bliksoft.javautils.app.ui.interfaces.ITitleProvider;
import cz.bliksoft.javautils.app.ui.interfaces.IVetoClose;
import cz.bliksoft.javautils.context.Context;
import cz.bliksoft.javautils.context.ContextSearchResult;
import cz.bliksoft.javautils.context.IContextProvider;
import cz.bliksoft.javautils.fx.controls.tabs.ContextTabPane.TabClosing;
import cz.bliksoft.javautils.xmlfilesystem.FileSystem;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.Property;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.beans.value.ObservableValue;
import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.layout.StackPane;

class ContextTabPaneTest {

	/** A document: its own context, title, icon, hint and close. */
	static class Doc extends StackPane implements IContextProvider, ITitleProvider, IIconSpecPropertyProvider,
			IHintProvider, IClose, IStackedComponent {
		final Context context = new Context("doc");
		final StringProperty title = new SimpleStringProperty();
		final StringProperty icon = new SimpleStringProperty();
		final StringProperty hint = new SimpleStringProperty();
		final BooleanProperty closeEnabled = new SimpleBooleanProperty(true);
		ContextTabPane pane;
		int closeCalls;
		int pushes;
		int pops;

		Doc(String name) {
			title.set(name);
			context.addValue(this);
		}

		@Override
		public Context getItemContext() {
			return context;
		}

		@Override
		public Property<String> titleProperty() {
			return title;
		}

		@Override
		public Property<String> iconSpecProperty() {
			return icon;
		}

		@Override
		public ObservableValue<String> hintProperty() {
			return hint;
		}

		@Override
		public void close() {
			closeCalls++;
			pane.closeTab(this);
		}

		@Override
		public BooleanProperty getCloseEnabled() {
			return closeEnabled;
		}

		@Override
		public void afterPush() {
			pushes++;
		}

		@Override
		public void beforePop() {
			pops++;
		}
	}

	/** A content without a context of its own, refusing to close while asked to. */
	static class Vetoing extends Label implements IVetoClose {
		boolean refuse = true;
		int asked;

		@Override
		public boolean canClose() {
			asked++;
			return !refuse;
		}
	}

	/** A value of the pane itself. */
	static class Workspace {
	}

	@BeforeAll
	static void startFx() throws Exception {
		CountDownLatch started = new CountDownLatch(1);
		try {
			Platform.startup(started::countDown);
		} catch (IllegalStateException alreadyRunning) {
			started.countDown();
		} catch (UnsupportedOperationException | Error noDisplay) {
			Assumptions.abort("JavaFX cannot start here: " + noDisplay);
		}
		assertTrue(started.await(10, TimeUnit.SECONDS));
	}

	@AfterEach
	void clearContext() throws Exception {
		onFx(() -> Context.setCurrentContext(new Context("empty")));
	}

	private static <T> T current(Class<T> key) {
		ContextSearchResult r = Context.getCurrentContext().getValue(key);
		return r.isValid() ? key.cast(r.getResult()) : null;
	}

	private static ContextTabPane pane(Doc... docs) {
		ContextTabPane pane = new ContextTabPane();
		for (Doc d : docs) {
			d.pane = pane;
			pane.addTab((String) null, d);
		}
		Context.setCurrentContext(pane.getItemContext());
		return pane;
	}

	@Test
	void theSelectedTabIsTheCurrentContext() throws Exception {
		onFx(() -> {
			Doc a = new Doc("a");
			Doc b = new Doc("b");
			ContextTabPane pane = pane(a, b);
			Workspace ws = new Workspace();
			pane.getOwnContext().addValue(ws);

			assertSame(b, current(Doc.class), "the last added tab is selected");
			pane.select(a);
			assertSame(a, current(Doc.class));
			assertSame(a, current(IClose.class), "the content's IClose before the pane's");
			assertSame(ws, current(Workspace.class), "the pane's own values below the tab's");
			assertEquals(List.of(a, b), pane.contents());
			assertEquals(1, a.pushes);
		});
	}

	@Test
	void closingTheLastTabEmptiesTheHolder() throws Exception {
		List<Node> closed = new ArrayList<>();
		Doc a = new Doc("a");
		onFx(() -> {
			ContextTabPane pane = pane(a);
			pane.setOnClosed(closed::add);
			assertTrue(pane.closeTab(a));
			assertNull(current(Doc.class));
			assertTrue(pane.getTabs().isEmpty());
		});
		assertEquals(List.of(a), closed);
		assertEquals(1, a.pops);
	}

	@Test
	void disabledLeavesClosingToCode() throws Exception {
		onFx(() -> {
			Vetoing v = new Vetoing();
			v.refuse = false;
			ContextTabPane pane = new ContextTabPane();
			pane.setClosing(TabClosing.DISABLED);
			Tab tab = pane.addTab("v", v);
			Context.setCurrentContext(pane.getItemContext());
			assertFalse(tab.isClosable());
			assertFalse(current(IClose.class).getCloseEnabled().get());
			assertFalse(pane.requestClose(v));
			current(IClose.class).close();
			assertTrue(pane.getTabs().contains(tab));
			assertTrue(pane.closeTab(v));
		});
	}

	@Test
	void enabledFollowsTheContentsClose() throws Exception {
		onFx(() -> {
			Doc a = new Doc("a");
			ContextTabPane pane = pane(a);
			Tab tab = pane.tabOf(a);
			assertTrue(tab.isClosable());
			a.closeEnabled.set(false);
			assertFalse(tab.isClosable());
			a.closeEnabled.set(true);

			// the header's close button asks the content, which closes itself
			tab.getOnCloseRequest().handle(new Event(Tab.TAB_CLOSE_REQUEST_EVENT));
			assertEquals(1, a.closeCalls);
			assertFalse(pane.getTabs().contains(tab));
		});
	}

	@Test
	void thePanesCloseAsksTheVeto() throws Exception {
		onFx(() -> {
			Vetoing v = new Vetoing();
			ContextTabPane pane = new ContextTabPane();
			Tab tab = pane.addTab("v", v);
			Context.setCurrentContext(pane.getItemContext());
			assertTrue(tab.isClosable());

			assertFalse(pane.requestClose(v));
			current(IClose.class).close(); // the window's Close action
			assertEquals(2, v.asked);
			assertTrue(pane.getTabs().contains(tab));

			v.refuse = false;
			current(IClose.class).close();
			assertFalse(pane.getTabs().contains(tab));
		});
	}

	@Test
	void forcedClosesDespiteAVeto() throws Exception {
		onFx(() -> {
			Vetoing v = new Vetoing();
			Doc a = new Doc("a");
			a.closeEnabled.set(false);
			ContextTabPane pane = pane(a);
			pane.addTab("v", v);
			pane.setClosing(TabClosing.FORCED);
			assertTrue(pane.tabOf(a).isClosable());
			assertTrue(pane.closeAll());
			assertEquals(0, v.asked);
			assertEquals(0, a.closeCalls);
		});
	}

	@Test
	void theHeaderFollowsTheContext() throws Exception {
		onFx(() -> {
			Doc a = new Doc("first");
			ContextTabPane pane = pane(a);
			Tab tab = pane.tabOf(a);
			assertEquals("first", tab.getText());
			a.title.set("renamed");
			assertEquals("renamed", tab.getText());

			assertNull(tab.getGraphic());
			a.icon.set("[P]:M0 0 L10 10");
			Node first = tab.getGraphic();
			assertNotNull(first);
			a.icon.set("[P]:M0 0 L10 0 L10 10");
			assertNotNull(tab.getGraphic());
			assertFalse(first == tab.getGraphic());

			assertNull(tab.getTooltip());
			a.hint.set("C:/work/a.bsgraph");
			assertEquals("C:/work/a.bsgraph", tab.getTooltip().getText());
			a.hint.set("");
			assertNull(tab.getTooltip());
		});
	}

	@Test
	void aReorderedTabStaysOpen() throws Exception {
		List<Node> closed = new ArrayList<>();
		Doc a = new Doc("a");
		Doc b = new Doc("b");
		AtomicReference<ContextTabPane> ref = new AtomicReference<>();
		onFx(() -> {
			ContextTabPane pane = pane(a, b);
			pane.setOnClosed(closed::add);
			Tab tab = pane.tabOf(a);
			pane.getTabs().remove(tab);
			pane.getTabs().add(tab);
			ref.set(pane);
		});
		onFx(() -> {
			assertTrue(closed.isEmpty());
			assertNotNull(ref.get().contextOf(ref.get().tabOf(a)));
			assertEquals(List.of(b, a), ref.get().contents());
		});
		assertEquals(0, a.pops);
	}

	@Test
	void theLoaderBuildsTabsFromChildEntries() throws Exception {
		// the file loaders are read once per JVM: import all those the builder tests
		// use
		for (String[] r : new String[][] { { "/cz/bliksoft/javautils/xmlfilesystem/FilesystemModule.xml", "fs" },
				{ "/cz/bliksoft/javautils/app/ui/BSAppUI.xml", "ui" } })
			try (InputStream in = getClass().getResourceAsStream(r[0])) {
				if (in != null)
					FileSystem.getDefault().importXml(in, "tabPaneTest-" + r[1]);
			}
		String xml = "<root xmlns=\"http://bliksoft.cz/XmlFilesystem\"><file name=\"test\"><file name=\"tabs\">\n" //
				+ "  <file name=\"pane\" type=\"ContextTabPane\">\n" //
				+ "    <attribute name=\"id\" value=\"pane\"/><attribute name=\"closing\" value=\"forced\"/>\n" //
				+ "    <attribute name=\"tabDragPolicy\" value=\"reorder\"/>\n" //
				+ "    <file name=\"one\" type=\"Label\"><attribute name=\"text\" value=\"First\"/></file>\n" //
				+ "    <file name=\"two\" type=\"Label\"/>\n" //
				+ "  </file>\n" //
				+ "</file></file></root>";
		FileSystem.getDefault().importXml(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
				"tabPaneTest");
		onFx(() -> {
			UIFragment f = UIComposer.buildFragment("test/tabs/pane");
			ContextTabPane pane = f.require("pane", ContextTabPane.class);
			assertEquals(TabClosing.FORCED, pane.getClosing());
			assertEquals(javafx.scene.control.TabPane.TabDragPolicy.REORDER, pane.getTabDragPolicy());
			assertEquals(2, pane.getTabs().size());
			assertEquals("First", pane.getTabs().get(0).getText());
			assertEquals("two", pane.getTabs().get(1).getText());
			assertSame(pane.getTabs().get(0), pane.getSelectionModel().getSelectedItem());
			assertTrue(pane.getTabs().get(1).isClosable());
		});
	}

	/** Runs on the FX thread and rethrows what failed there. */
	private static void onFx(ThrowingRunnable r) throws Exception {
		AtomicReference<Throwable> error = new AtomicReference<>();
		CountDownLatch done = new CountDownLatch(1);
		Platform.runLater(() -> {
			try {
				r.run();
			} catch (Throwable t) {
				error.set(t);
			} finally {
				done.countDown();
			}
		});
		assertTrue(done.await(10, TimeUnit.SECONDS));
		if (error.get() instanceof Exception e)
			throw e;
		if (error.get() instanceof Error e)
			throw e;
	}

	interface ThrowingRunnable {
		void run() throws Exception;
	}
}
