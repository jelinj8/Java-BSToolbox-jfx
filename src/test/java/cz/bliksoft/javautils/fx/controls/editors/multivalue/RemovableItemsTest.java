package cz.bliksoft.javautils.fx.controls.editors.multivalue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import cz.bliksoft.javautils.app.BSAppJFXMessages;
import javafx.application.Platform;
import javafx.collections.ListChangeListener;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.TableView;

/** Removability of rows, removeSelected, and the TableListEditor. */
class RemovableItemsTest {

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

	private static Button removeButton(Parent editor) {
		String remove = BSAppJFXMessages.getString("editor.button.remove");
		return editor.lookupAll(".button").stream().filter(Button.class::isInstance).map(Button.class::cast)
				.filter(b -> b.getTooltip() != null && b.getTooltip().getText().startsWith(remove)).findFirst()
				.orElseThrow();
	}

	@Test
	void aListRemovesOnlyRemovableItems() throws Exception {
		onFx(() -> {
			ListEditor<String> editor = new ListEditor<>();
			editor.loadFrom(List.of("keep", "drop"));
			editor.setRemovable(item -> !item.equals("keep"));
			Button remove = removeButton(editor);
			assertTrue(remove.isDisabled()); // nothing selected

			editor.table().getSelectionModel().select(0);
			assertTrue(remove.isDisabled());
			remove.fire();
			assertFalse(editor.removeSelected());
			assertEquals(List.of("keep", "drop"), editor.getItems());

			editor.table().getSelectionModel().select(1);
			assertFalse(remove.isDisabled());
			remove.fire();
			assertEquals(List.of("keep"), editor.getItems());

			editor.setRemovable(null);
			editor.table().getSelectionModel().select(0);
			assertFalse(remove.isDisabled());
		});
	}

	@Test
	void aCustomRemoveActionCanConfirmAndDelegate() throws Exception {
		onFx(() -> {
			ListEditor<String> editor = new ListEditor<>();
			editor.loadFrom(List.of("a", "b"));
			AtomicInteger asked = new AtomicInteger();
			editor.setRemoveAction(() -> {
				asked.incrementAndGet();
				editor.removeSelected();
			});
			editor.setRemovable(item -> !item.equals("a"));
			editor.table().getSelectionModel().select(0);
			removeButton(editor).fire(); // disabled: not even asked
			assertEquals(0, asked.get());
			editor.table().getSelectionModel().select(1);
			removeButton(editor).fire();
			assertEquals(1, asked.get());
			assertEquals(List.of("a"), editor.getItems());
		});
	}

	@Test
	void aMoveIsOneChangeOfTheItems() throws Exception {
		onFx(() -> {
			ListEditor<String> editor = new ListEditor<>();
			editor.setOrderingEnabled(true);
			editor.loadFrom(List.of("a", "b", "c"));
			List<List<String>> seen = new ArrayList<>();
			editor.getItems().addListener((ListChangeListener<String>) c -> seen.add(List.copyOf(editor.getItems())));
			editor.table().getSelectionModel().select(0);
			editor.lookupAll(".button").stream().map(Button.class::cast)
					.filter(b -> b.getTooltip() != null && b.getTooltip().getText()
							.startsWith(BSAppJFXMessages.getString("editor.button.moveDown")))
					.findFirst().orElseThrow().fire();
			assertEquals(List.of(List.of("b", "a", "c")), seen);
			assertEquals(1, editor.getSelectedIndex());
		});
	}

	@Test
	void keyValueRowsFollowTheirKey() throws Exception {
		onFx(() -> {
			KeyValueEditor<Object> editor = new KeyValueEditor<>();
			Map<String, Object> values = new LinkedHashMap<>();
			values.put("required", "x");
			values.put("optional", "y");
			editor.loadFrom(values);
			editor.setRemovable(key -> !key.equals("required"));
			TableView<?> table = (TableView<?>) editor.lookup(".table-view");
			Button remove = removeButton(editor);

			table.getSelectionModel().select(0);
			assertEquals("required", editor.getSelectedKey());
			assertTrue(remove.isDisabled());
			assertFalse(editor.removeSelected());

			table.getSelectionModel().select(1);
			assertFalse(remove.isDisabled());
			remove.fire();
			assertEquals(1, table.getItems().size()); // the row went, not only the value
			assertEquals(Map.of("required", "x"), Map.copyOf(editor.getValues()));
		});
	}

	@Test
	void aTableListEditorShowsColumnsAndEditsOnDemand() throws Exception {
		onFx(() -> {
			TableListEditor<String[]> editor = new TableListEditor<>();
			editor.addColumn("Name", 80, item -> item[0]);
			editor.addColumn("Type", 80, item -> item[1], item -> "type " + item[1]);
			editor.loadFrom(List.<String[]>of(new String[] { "db", "jdbc" }));
			AtomicReference<String> edited = new AtomicReference<>();
			editor.setEditAction(() -> edited.set(editor.getSelectedItem()[0]));
			assertEquals(List.of("Name", "Type"),
					editor.table().getColumns().stream().map(c -> c.getText()).toList());
			assertFalse(editor.table().isEditable());

			editor.table().getSelectionModel().select(0);
			editor.runEditAction();
			assertEquals("db", edited.get());
			editor.setRemovable(item -> false);
			assertFalse(editor.removeSelected());
			editor.setRemovable(null);
			assertTrue(editor.removeSelected());
			assertTrue(editor.getItems().isEmpty());
		});
	}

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
