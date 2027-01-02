package cz.bliksoft.javautils.fx.controls.editors.multivalue;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

import cz.bliksoft.javautils.fx.controls.codebooks.CodebookField;
import cz.bliksoft.javautils.fx.controls.codebooks.providers.ListCodebookPopupProvider;
import javafx.application.Platform;
import javafx.beans.property.ObjectProperty;
import javafx.beans.value.ObservableBooleanValue;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.event.EventHandler;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.control.skin.ComboBoxListViewSkin;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

/**
 * Display/edit-mode table cell for the key column. Shows the key as text in
 * display mode. Double-click or ENTER starts inline edit. On commit, focus
 * moves to the value column of the same row - except when the commit was
 * triggered by focus moving elsewhere (see {@link EditFocusWatcher}), which is
 * respected instead.
 *
 * <p>
 * Keys are unique - it's a map editor: the registry's keys are proposed sorted
 * by name (ignoring case), only those no other row uses yet and - while a key
 * is typed - only those containing the typed text (see {@link KeyProposals});
 * a proposal clicked in the list is committed at once, one highlighted with the
 * arrow keys on ENTER / TAB. Committing a key another row already
 * has is rejected (the edit is cancelled and that other row gets selected
 * instead).
 */
final class KeyTableCell<V> extends TableCell<KVEntry<V>, String> {

	private final ObjectProperty<Map<String, Class<?>>> registryProperty;
	private final ObservableBooleanValue keysRestrictedToRegistry;
	private final TableColumn<KVEntry<V>, ?> valueColumn;
	private final ObservableBooleanValue editable;
	private final ObjectProperty<Function<String, Node>> keyGraphic;
	private final ObjectProperty<Function<String, String>> keyTooltip;

	private static final double TOOLTIP_WIDTH = 400;

	private KVEntry<V> currentEntry = null;
	private String originalKey;
	private final EditFocusWatcher focusWatcher = new EditFocusWatcher();
	private boolean committingOnFocusLoss = false;

	KeyTableCell(ObjectProperty<Map<String, Class<?>>> registryProperty,
			ObservableBooleanValue keysRestrictedToRegistry, TableColumn<KVEntry<V>, ?> valueColumn,
			ObservableBooleanValue editable, ObjectProperty<Function<String, Node>> keyGraphic,
			ObjectProperty<Function<String, String>> keyTooltip) {
		this.registryProperty = registryProperty;
		this.keysRestrictedToRegistry = keysRestrictedToRegistry;
		this.valueColumn = valueColumn;
		this.editable = editable;
		this.keyGraphic = keyGraphic;
		this.keyTooltip = keyTooltip;

		setOnMouseClicked(e -> {
			if (e.getClickCount() == 2 && !isEmpty())
				startEdit();
		});
	}

	@Override
	public void startEdit() {
		if (!editable.get() || isEmpty() || getTableRow() == null || getTableRow().getItem() == null)
			return;
		originalKey = getItem() != null ? getItem() : "";
		super.startEdit();

		Map<String, Class<?>> registry = registryProperty.get();
		if (registry != null && keysRestrictedToRegistry.get()) {
			List<String> available = KeyProposals.available(registry.keySet(),
					k -> !k.equals(originalKey) && findOtherEntryWithKey(k) != null);
			CodebookField<String> field = new CodebookField<>(new ListCodebookPopupProvider<>(available));
			field.setMaxWidth(Double.MAX_VALUE);
			if (!originalKey.isBlank())
				field.setValue(originalKey);
			field.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
				if (e.getCode() == KeyCode.ESCAPE) {
					e.consume();
					cancelEdit();
				} else if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.TAB) {
					e.consume();
					doCommit(field.getValue());
				}
			});
			field.valueProperty().addListener((obs, o, n) -> {
				if (isEditing())
					doCommit(n);
			});
			setText(null);
			setGraphic(field);
			setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
			watchFocus(field, field::getValue);
			EditorFocus.requestLater(field);
		} else if (registry != null) {
			// sorted, without the keys of the other rows, narrowed to those containing
			// the typed text
			FilteredList<String> proposals = new FilteredList<>(FXCollections.observableArrayList(KeyProposals
					.available(registry.keySet(), k -> !k.equals(originalKey) && findOtherEntryWithKey(k) != null)));
			ComboBox<String> combo = new ComboBox<>(proposals);
			// the row highlighted with the arrow keys (-1 = none); tracked here, as the
			// combo selects a row of its own when its list opens or changes
			int[] highlight = { -1 };
			combo.setEditable(true);
			combo.setMaxWidth(Double.MAX_VALUE);
			if (!originalKey.isBlank())
				combo.getEditor().setText(originalKey);
			combo.getEditor().textProperty().addListener((obs, o, n) -> Platform.runLater(() -> {
				if (!isEditing())
					return;
				TextField editor = combo.getEditor();
				String typed = editor.getText();
				String highlighted = combo.getSelectionModel().getSelectedItem();
				// moving through the list (arrow keys) puts the highlighted key in the editor
				if (highlighted != null && highlighted.equals(typed))
					return;
				highlight[0] = -1;
				if (highlighted != null) {
					// typed over a highlighted key: drop the highlight (which would clear the
					// text when the narrowed list no longer holds it), keeping the text
					int caret = editor.getCaretPosition();
					combo.getSelectionModel().clearSelection();
					if (!Objects.equals(editor.getText(), typed)) {
						editor.setText(typed);
						editor.positionCaret(Math.min(caret, typed != null ? typed.length() : 0));
					}
				}
				// the key being edited, unchanged, proposes them all
				boolean unchanged = Objects.equals(typed, originalKey);
				boolean wasShowing = combo.isShowing();
				proposals.setPredicate(unchanged ? null : k -> KeyProposals.matches(k, typed));
				if (proposals.isEmpty())
					combo.hide();
				else if (wasShowing) {
					// the popup sizes itself only when shown - reopen it for the new rows
					combo.hide();
					combo.show();
				} else if (!unchanged && editor.isFocused() && typed != null && !typed.isBlank())
					combo.show();
			}));
			// a proposal clicked in the list is the key (like the registry-restricted
			// popup); arrow keys only highlight one, ENTER / TAB take it
			combo.setCellFactory(lv -> {
				ListCell<String> cell = new ListCell<>() {
					@Override
					protected void updateItem(String item, boolean empty) {
						super.updateItem(item, empty);
						setText(empty ? null : item);
					}
				};
				cell.setOnMouseReleased(e -> {
					if (!cell.isEmpty() && cell.getItem() != null && isEditing())
						doCommit(cell.getItem());
				});
				return cell;
			});
			// the arrow keys move the highlight here and ENTER / TAB commit the key - also
			// in the open list, which gets the keys first (a popup takes them from its
			// owner window): it would move on from its focused first row, skipping it, and
			// only take the highlighted row on ENTER
			EventHandler<KeyEvent> arrows = e -> {
				if (e.getCode() == KeyCode.DOWN || e.getCode() == KeyCode.UP) {
					e.consume();
					moveHighlight(combo, highlight, e.getCode() == KeyCode.DOWN ? 1 : -1);
				} else if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.TAB) {
					e.consume();
					combo.hide();
					doCommit(combo.getEditor().getText());
				}
			};
			combo.skinProperty().addListener((obs, o, skin) -> {
				if (skin instanceof ComboBoxListViewSkin<?> listSkin
						&& listSkin.getPopupContent() instanceof ListView<?> list)
					list.addEventFilter(KeyEvent.KEY_PRESSED, arrows);
			});
			combo.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
				if (e.getCode() == KeyCode.ESCAPE) {
					e.consume();
					cancelEdit();
				} else if (e.getCode() == KeyCode.DOWN || e.getCode() == KeyCode.UP) {
					arrows.handle(e);
				} else if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.TAB) {
					e.consume();
					doCommit(combo.getEditor().getText());
				}
			});
			setText(null);
			setGraphic(combo);
			setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
			watchFocus(combo, () -> combo.getEditor().getText());
			EditorFocus.requestLater(combo);
		} else {
			TextField tf = new TextField(originalKey);
			tf.setMaxWidth(Double.MAX_VALUE);
			tf.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
				if (e.getCode() == KeyCode.ESCAPE) {
					e.consume();
					cancelEdit();
				} else if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.TAB) {
					e.consume();
					doCommit(tf.getText());
				}
			});
			setText(null);
			setGraphic(tf);
			setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
			watchFocus(tf, tf::getText);
			EditorFocus.requestLater(tf);
		}
	}

	/**
	 * Highlights the proposal {@code step} rows from the highlighted one
	 * ({@code highlight[0]}, the first for none), showing the list; the editor then
	 * holds that key.
	 */
	private static void moveHighlight(ComboBox<String> combo, int[] highlight, int step) {
		int size = combo.getItems().size();
		if (size == 0)
			return;
		int current = highlight[0] < size ? highlight[0] : -1;
		int next = current < 0 ? 0 : Math.max(0, Math.min(size - 1, current + step));
		highlight[0] = next;
		if (!combo.isShowing())
			combo.show();
		combo.getSelectionModel().select(next);
		if (combo.getSkin() instanceof ComboBoxListViewSkin<?> skin
				&& skin.getPopupContent() instanceof ListView<?> list)
			list.scrollTo(Math.max(0, next - 3));
		combo.getEditor().end();
	}

	private void watchFocus(Node editor, Supplier<String> pendingValue) {
		focusWatcher.watch(getScene(), editor, () -> {
			if (!isEditing())
				return;
			committingOnFocusLoss = true;
			try {
				doCommit(pendingValue.get());
			} finally {
				committingOnFocusLoss = false;
			}
		});
	}

	private void doCommit(String value) {
		String k = value != null ? value : "";
		KVEntry<V> clash = k.isBlank() ? null : findOtherEntryWithKey(k);
		if (clash != null) {
			cancelEdit();
			TableView<KVEntry<V>> tv = getTableView();
			if (tv != null && !committingOnFocusLoss) {
				tv.getSelectionModel().select(clash);
				tv.scrollTo(clash);
			}
			return;
		}
		commitEdit(k);
	}

	/**
	 * Another row (not this cell's own) already using {@code key}, or {@code null}.
	 */
	private KVEntry<V> findOtherEntryWithKey(String key) {
		TableView<KVEntry<V>> tv = getTableView();
		if (tv == null)
			return null;
		for (KVEntry<V> e : tv.getItems())
			if (e != currentEntry && Objects.equals(e.key.get(), key))
				return e;
		return null;
	}

	@Override
	public void commitEdit(String newKey) {
		focusWatcher.stop();
		// End edit state before updating model so the extractor-triggered UPDATE
		// event does not cause TableViewSkin to cancel the already-finished edit.
		super.commitEdit(newKey);
		String k = newKey != null ? newKey : "";
		if (currentEntry != null && !Objects.equals(currentEntry.key.get(), k))
			currentEntry.key.set(k);
		showDisplayState(newKey);
		if (committingOnFocusLoss)
			return;
		// Move focus to the value cell of the same row.
		int row = getTableRow() != null ? getTableRow().getIndex() : -1;
		Platform.runLater(() -> {
			TableView<KVEntry<V>> tv = getTableView();
			if (tv != null && row >= 0)
				tv.edit(row, valueColumn);
		});
	}

	@Override
	public void cancelEdit() {
		focusWatcher.stop();
		super.cancelEdit();
		showDisplayState(getItem());
	}

	@Override
	protected void updateItem(String item, boolean empty) {
		super.updateItem(item, empty);
		if (isEditing())
			return;

		currentEntry = (!empty && getTableRow() != null) ? getTableRow().getItem() : null;

		if (empty || currentEntry == null) {
			setText(null);
			setGraphic(null);
			setTooltip(null);
			return;
		}
		showDisplayState(item);
	}

	private void showDisplayState(String key) {
		setText(key != null ? key : "");
		Function<String, Node> factory = keyGraphic.get();
		Node graphic = factory != null && key != null && !key.isBlank() ? factory.apply(key) : null;
		setGraphic(graphic);
		setContentDisplay(graphic != null ? ContentDisplay.RIGHT : ContentDisplay.TEXT_ONLY);
		Function<String, String> texts = keyTooltip.get();
		String tip = texts != null && key != null && !key.isBlank() ? texts.apply(key) : null;
		if (tip == null || tip.isBlank())
			setTooltip(null);
		else if (getTooltip() == null || !tip.equals(getTooltip().getText())) {
			Tooltip tooltip = new Tooltip(tip);
			tooltip.setWrapText(true);
			tooltip.setMaxWidth(TOOLTIP_WIDTH);
			setTooltip(tooltip);
		}
	}
}
