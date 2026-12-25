package cz.bliksoft.javautils.app.ui.builder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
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

import cz.bliksoft.javautils.exceptions.InitializationException;
import cz.bliksoft.javautils.fx.controls.editors.multivalue.KeyValueEditor;
import cz.bliksoft.javautils.fx.controls.editors.multivalue.ListEditor;
import cz.bliksoft.javautils.fx.controls.editors.multivalue.TableListEditor;
import cz.bliksoft.javautils.xmlfilesystem.FileSystem;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * {@link UIComposer#buildFragment}: a definition built by the builder, its
 * parts taken by id and finished in code; the multivalue editor loaders.
 */
class UIFragmentTest {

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

		// the loaders: type="Class" from BSToolbox, the UI ones from BSAppUI
		importResource("/cz/bliksoft/javautils/xmlfilesystem/FilesystemModule.xml", "fragmentTest-fs");
		importResource("/cz/bliksoft/javautils/app/ui/BSAppUI.xml", "fragmentTest-ui");

		String xml = "<root xmlns=\"" + NS + "\"><file name=\"test\"><file name=\"fragments\">\n" //
				+ "  <file name=\"panel\" type=\"VBox\">\n" //
				+ "    <file name=\"caption\" type=\"Label\"><attribute name=\"text\" value=\"Resources\"/></file>\n" //
				+ "    <file name=\"list\" type=\"Class\">\n" //
				+ "      <attribute name=\"class\" value=\"" + TableListEditor.class.getName() + "\"/>\n" //
				+ "      <attribute name=\"id\" value=\"list\"/>\n" //
				+ "    </file>\n" //
				+ "    <file name=\"ok\" type=\"Button\"><attribute name=\"id\" value=\"ok\"/></file>\n" //
				+ "  </file>\n" //
				+ "  <file name=\"editors\" type=\"VBox\">\n" //
				+ "    <file name=\"values\" type=\"ListEditor\">\n" //
				+ "      <attribute name=\"id\" value=\"values\"/><attribute name=\"title\" value=\"Values\"/>\n" //
				+ "      <attribute name=\"ordering\" value=\"true\"/>\n" //
				+ "    </file>\n" //
				+ "    <file name=\"rows\" type=\"TableListEditor\">\n" //
				+ "      <attribute name=\"id\" value=\"rows\"/><attribute name=\"title\" value=\"Rows\"/>\n" //
				+ "      <attribute name=\"placeholder\" value=\"No rows\"/>\n" //
				+ "    </file>\n" //
				+ "    <file name=\"props\" type=\"KeyValueEditor\">\n" //
				+ "      <attribute name=\"id\" value=\"props\"/><attribute name=\"title\" value=\"Properties\"/>\n" //
				+ "      <attribute name=\"typedValues\" value=\"true\"/><attribute name=\"ordering\" value=\"true\"/>\n" //
				+ "    </file>\n" //
				+ "  </file>\n" //
				+ "  <file name=\"twice\" type=\"VBox\">\n" //
				+ "    <file name=\"a\" type=\"Label\"><attribute name=\"id\" value=\"same\"/></file>\n" //
				+ "    <file name=\"b\" type=\"Label\"><attribute name=\"id\" value=\"same\"/></file>\n" //
				+ "  </file>\n" //
				+ "  <file name=\"window\" type=\"VBox\">\n" //
				+ "    <file name=\"status\" type=\"Label\"><attribute name=\"id\" value=\"status\"/></file>\n" //
				+ "    <file name=\"left\" type=\"Button\"><attribute name=\"id\" value=\"save\"/></file>\n" //
				+ "    <file name=\"right\" type=\"Button\"><attribute name=\"id\" value=\"save\"/></file>\n" //
				+ "  </file>\n" //
				+ "  <file name=\"menu\" type=\"Menu\">\n" //
				+ "    <file name=\"open\" type=\"MenuItem\"><attribute name=\"id\" value=\"open\"/></file>\n" //
				+ "  </file>\n" //
				+ "</file></file></root>";
		FileSystem.getDefault().importXml(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
				"fragmentTest");
	}

	private static void importResource(String path, String name) throws Exception {
		try (InputStream in = UIFragmentTest.class.getResourceAsStream(path)) {
			if (in != null)
				FileSystem.getDefault().importXml(in, name);
		}
	}

	@Test
	void partsAreTakenByIdBeforeTheFragmentIsInAScene() throws Exception {
		onFx(() -> {
			UIFragment f = UIComposer.buildFragment("test/fragments/panel");
			VBox root = f.root(VBox.class);
			assertNull(root.getScene());
			assertEquals(3, root.getChildren().size());
			assertTrue(root.getChildren().get(0) instanceof Label);

			@SuppressWarnings("unchecked")
			TableListEditor<String> list = f.require("list", TableListEditor.class);
			assertSame(root.getChildren().get(1), list);
			assertEquals("list", list.getId());
			Button ok = f.require("ok", Button.class);
			assertSame(root.getChildren().get(2), ok);

			assertTrue(f.get("ok", Button.class).isPresent());
			assertFalse(f.get("ok", Label.class).isPresent());
			assertFalse(f.get("missing", Button.class).isPresent());
		});
	}

	@Test
	void aMissingOrMistypedPartNamesTheDefinition() throws Exception {
		onFx(() -> {
			UIFragment f = UIComposer.buildFragment("test/fragments/panel");
			IllegalStateException missing = assertThrows(IllegalStateException.class,
					() -> f.require("missing", Button.class));
			assertTrue(missing.getMessage().contains("panel"), missing.getMessage());
			assertTrue(missing.getMessage().contains("'missing'"), missing.getMessage());
			IllegalStateException wrongType = assertThrows(IllegalStateException.class,
					() -> f.require("ok", Label.class));
			assertTrue(wrongType.getMessage().contains("Button"), wrongType.getMessage());
		});
	}

	@Test
	void anIdUsedTwiceIsRefused() throws Exception {
		onFx(() -> {
			InitializationException e = assertThrows(InitializationException.class,
					() -> UIComposer.buildFragment("test/fragments/twice"));
			assertTrue(String.valueOf(e.getCause()).contains("Duplicate id 'same'"), String.valueOf(e.getCause()));
		});
	}

	@Test
	void aMissingDefinitionIsReported() throws Exception {
		onFx(() -> {
			InitializationException e = assertThrows(InitializationException.class,
					() -> UIComposer.buildFragment("test/fragments/nothing"));
			assertTrue(e.getMessage().contains("test/fragments/nothing"), e.getMessage());
		});
	}

	@Test
	void aMenuFragmentExposesItsItems() throws Exception {
		onFx(() -> {
			UIFragment f = UIComposer.buildFragment("test/fragments/menu");
			Menu menu = f.root(Menu.class);
			MenuItem open = f.require("open", MenuItem.class);
			assertSame(menu.getItems().get(0), open);
			assertEquals("open", open.getId());
		});
	}

	@Test
	void theEditorLoadersApplyTheirAttributes() throws Exception {
		onFx(() -> {
			UIFragment f = UIComposer.buildFragment("test/fragments/editors");

			ListEditor<?> values = f.require("values", ListEditor.class);
			assertFalse(values instanceof TableListEditor);
			assertEquals("Values", values.getTitle());
			assertTrue(values.isOrderingEnabled());

			TableListEditor<?> rows = f.require("rows", TableListEditor.class);
			assertEquals("Rows", rows.getTitle());
			assertFalse(rows.isOrderingEnabled());
			TableView<?> table = (TableView<?>) rows.lookup(".table-view");
			assertEquals("No rows", ((Label) table.getPlaceholder()).getText());

			KeyValueEditor<?> props = f.require("props", KeyValueEditor.class);
			assertEquals("Properties", props.getTitle());
			assertTrue(props.isTypedValueMode());
			assertTrue(props.isOrderingEnabled());
		});
	}

	@Test
	void aWindowBuildGivesItsPartsToo() throws Exception {
		onFx(() -> {
			Stage stage = new Stage();
			UIFragment ui = UIComposer.buildUI(FileSystem.getRoot().getFile("test/fragments/window"), stage);
			VBox root = ui.root(VBox.class);
			assertSame(stage.getScene().getRoot(), root);
			assertSame(root.getChildren().get(0), ui.require("status", Label.class));
		});
	}

	@Test
	void anIdRepeatedInAWindowIsAmbiguous() throws Exception {
		onFx(() -> {
			UIFragment ui = UIComposer.buildUI(FileSystem.getRoot().getFile("test/fragments/window"), new Stage());
			VBox root = ui.root(VBox.class);
			IllegalStateException e = assertThrows(IllegalStateException.class, () -> ui.require("save", Button.class));
			assertTrue(e.getMessage().contains("used 2 times"), e.getMessage());
			assertThrows(IllegalStateException.class, () -> ui.get("save", Button.class));
			assertEquals(java.util.List.of(root.getChildren().get(1), root.getChildren().get(2)),
					ui.getAll("save", Button.class));
			assertTrue(ui.getAll("save", Label.class).isEmpty());
			assertTrue(ui.getAll("missing", Button.class).isEmpty());
		});
	}

	@Test
	void theSameDefinitionAsAFragmentRefusesTheRepeatedId() throws Exception {
		onFx(() -> assertThrows(InitializationException.class,
				() -> UIComposer.buildFragment("test/fragments/window")));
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
