package cz.bliksoft.javautils.app.ui.builder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import cz.bliksoft.javautils.app.ui.BSAppUI;
import cz.bliksoft.javautils.app.ui.components.MessageStatusProvider;
import cz.bliksoft.javautils.context.Context;
import cz.bliksoft.javautils.xmlfilesystem.FileSystem;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.MenuBar;
import javafx.scene.control.ToolBar;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * {@code skeleton_templates.xml}: an app imports it, links the main window and
 * adds its own items to the skeleton's paths.
 */
class SkeletonTemplatesTest {

	private static final String NS = "http://bliksoft.cz/XmlFilesystem";

	@BeforeAll
	static void setUp() throws Exception {
		CountDownLatch started = new CountDownLatch(1);
		try {
			Platform.startup(started::countDown);
		} catch (IllegalStateException alreadyRunning) {
			started.countDown();
		} catch (UnsupportedOperationException | Error noDisplay) {
			Assumptions.abort("JavaFX cannot start here: " + noDisplay);
		}
		assertTrue(started.await(10, TimeUnit.SECONDS));

		importResource("/cz/bliksoft/javautils/xmlfilesystem/FilesystemModule.xml", "skeletonTest-fs");
		importResource("/cz/bliksoft/javautils/app/ui/BSAppUI.xml", "skeletonTest-ui");

		String app = "<root xmlns=\"" + NS + "\">\n" //
				+ "  <classpath path=\"cz/bliksoft/javautils/app/ui/skeleton_templates.xml\"/>\n" //
				+ "  <file name=\"skeletonTest\">\n" //
				+ "    <symlink name=\"main\" type=\"UIPane\" target-id=\"ui.skeleton.main\">\n" //
				+ "      <attribute name=\"title\" value=\"Skeleton test\"/>\n" //
				+ "    </symlink>\n" //
				+ "  </file>\n" //
				+ "  <file name=\"core\"><file name=\"ui\"><file name=\"skeleton\">\n" //
				+ "    <file name=\"menubar\">\n" //
				+ "      <file name=\"fileMenu\" type=\"Menu\"><attribute name=\"text\" value=\"File\"/>"
				+ "<file name=\"quit\" type=\"MenuItem\"><attribute name=\"text\" value=\"Quit\"/></file></file>\n" //
				+ "    </file>\n" //
				+ "    <file name=\"toolbar\"><file name=\"left\">\n" //
				+ "      <file name=\"file\" type=\"ToolBar\">\n" //
				+ "        <file name=\"New\" type=\"Button\"><attribute name=\"id\" value=\"new\"/></file>\n" //
				+ "      </file>\n" //
				+ "    </file></file>\n" //
				+ "    <file name=\"statusbar\"><file name=\"right\">\n" //
				+ "      <file name=\"user\" type=\"Label\"><attribute name=\"id\" value=\"user\"/>"
				+ "<attribute name=\"text\" value=\"admin\"/></file>\n" //
				+ "    </file></file>\n" //
				+ "  </file></file></file>\n" //
				+ "</root>";
		FileSystem.getDefault().importXml(new ByteArrayInputStream(app.getBytes(StandardCharsets.UTF_8)),
				"skeletonTest");
	}

	private static void importResource(String path, String name) throws Exception {
		try (InputStream in = SkeletonTemplatesTest.class.getResourceAsStream(path)) {
			if (in != null)
				FileSystem.getDefault().importXml(in, name);
		}
	}

	@Test
	void theLinkedMainWindowHasTheSkeletonWithTheAppsItems() throws Exception {
		onFx(() -> {
			Stage stage = new Stage();
			UIFragment ui = UIComposer.buildUI(FileSystem.getRoot().getFile("skeletonTest/main"), stage);
			BorderPane main = ui.root(BorderPane.class);
			assertEquals("Skeleton test", stage.getTitle(), "the link's own attribute");

			VBox top = assertInstanceOf(VBox.class, main.getTop());
			MenuBar menus = assertInstanceOf(MenuBar.class, top.getChildren().get(0));
			assertEquals("File", menus.getMenus().get(0).getText());
			HBox toolbar = assertInstanceOf(HBox.class, top.getChildren().get(1));
			assertEquals(3, toolbar.getChildren().size(), "left, middle, right");
			HBox left = assertInstanceOf(HBox.class, toolbar.getChildren().get(0));
			ToolBar file = assertInstanceOf(ToolBar.class, left.getChildren().get(0));
			assertSame(ui.require("new", Button.class), file.getItems().get(0));

			HBox status = assertInstanceOf(HBox.class, main.getBottom());
			assertEquals(4, status.getChildren().size(), "left, filler, message, right");
			MessageStatusProvider message = assertInstanceOf(MessageStatusProvider.class, status.getChildren().get(2));
			HBox right = assertInstanceOf(HBox.class, status.getChildren().get(3));
			assertSame(ui.require("user", Label.class), right.getChildren().get(0));

			// a current context of its own (the current holder is under the root the label listens on)
			Context previous = Context.getCurrentContext().getContext();
			Context.setCurrentContext(new Context("skeletonTest"));
			try {
				BSAppUI.showStatusMessage("Saved");
			} finally {
				if (previous != null)
					Context.setCurrentContext(previous);
				else
					Context.getCurrentContext().removeAllContexts();
			}
			assertEquals("Saved", message.getText());
			assertTrue(message.isVisible());
		});
	}

	interface ThrowingRunnable {
		void run() throws Exception;
	}

	/** Runs on the FX thread and rethrows what failed there. */
	private static void onFx(ThrowingRunnable r) throws Exception {
		AtomicReference<Throwable> error = new AtomicReference<>();
		CountDownLatch done = new CountDownLatch(1);
		Platform.runLater(() -> {
			try {
				r.run();
			} catch (Throwable e) {
				error.set(e);
			} finally {
				done.countDown();
			}
		});
		assertTrue(done.await(20, TimeUnit.SECONDS));
		if (error.get() instanceof Exception e)
			throw e;
		if (error.get() instanceof Error e)
			throw e;
	}
}
