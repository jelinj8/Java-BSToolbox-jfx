package cz.bliksoft.javautils.fx.controls.editors.multivalue;

import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import cz.bliksoft.javautils.app.BSAppJFXMessages;
import cz.bliksoft.javautils.app.ui.BSAppUI;
import cz.bliksoft.javautils.app.ui.actions.IconBinder;
import cz.bliksoft.javautils.app.ui.actions.IUIAction;
import cz.bliksoft.javautils.app.ui.actions.ShortcutFileLoader;
import cz.bliksoft.javautils.app.ui.interfaces.IIconSpecPropertyProvider;
import cz.bliksoft.javautils.app.ui.interfaces.ITitleProvider;
import cz.bliksoft.javautils.fx.controls.editors.IValueEditorProvider;
import cz.bliksoft.javautils.fx.controls.editors.ValueEditorFactory;
import cz.bliksoft.javautils.fx.tools.IconspecUtils;
import cz.bliksoft.javautils.fx.tools.ImageUtils;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.DoubleBinding;
import javafx.beans.property.ObjectProperty;
import javafx.scene.Node;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.beans.value.ChangeListener;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SplitMenuButton;
import javafx.scene.control.TableRow;
import javafx.scene.control.Tooltip;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

/**
 * Reusable single-column list editor.
 *
 * <p>
 * Each item is displayed as text and edited inline on double-click or ENTER.
 * The editor type is supplied via {@link IValueEditorProvider}. The
 * {@link #getItems() items} list is a live {@link ObservableList} that updates
 * as the user edits.
 *
 * @param <V> the type of items in the list
 */
public class ListEditor<V> extends VBox {

	private final StringProperty title = new SimpleStringProperty();
	private final ObjectProperty<IValueEditorProvider<V>> valueProvider = new SimpleObjectProperty<>();

	private final ObservableList<V> items = FXCollections.observableArrayList();

	// No extractor — extractor-triggered UPDATE events cause TableViewSkin to
	// cancel
	// the active edit. Instead, items is kept in sync via direct per-entry value
	// listeners.
	private final ObservableList<ListEntry<V>> entries = FXCollections.observableArrayList();
	private final Map<ListEntry<V>, ChangeListener<V>> entryValueListeners = new IdentityHashMap<>();

	private final ReadOnlyObjectWrapper<V> selectedItem = new ReadOnlyObjectWrapper<>();
	private TableView<ListEntry<V>> table;
	private final TableColumn<ListEntry<V>, V> valCol = new TableColumn<>("");
	/** Whether a row may be removed; {@code null}: every row. */
	private final ObjectProperty<Predicate<? super V>> removable = new SimpleObjectProperty<>();
	private final SimpleBooleanProperty removeAllowed = new SimpleBooleanProperty();
	/** A subclass shows the header of its columns. */
	boolean tableHeaderShown = false;

	private Supplier<V> addItemSupplier = null;
	private Runnable addAction;
	private Runnable removeAction;
	private boolean addEnabled = true;
	private Runnable editAction = null;
	private Runnable previewAction = null;
	private IUIAction itemAction = null;
	private boolean orderingEnabled = false;
	/** See {@link #setInsertAfterSelection}. */
	private boolean insertAfterSelection = false;
	private boolean suppressEntrySync = false;

	private static final double DEFAULT_CELL_HEIGHT = 26.0;

	private final KeyCombination kcAdd = loadEditorKey("multivalue-editors/add", KeyCode.INSERT);
	private final KeyCombination kcAddMenu = loadEditorKey("multivalue-editors/add-menu", KeyCode.INSERT,
			KeyCombination.SHIFT_DOWN);
	private final KeyCombination kcRemove = loadEditorKey("multivalue-editors/remove", KeyCode.DELETE);
	private final KeyCombination kcPreview = loadEditorKey("multivalue-editors/preview", KeyCode.F3);
	private final KeyCombination kcMoveUp = loadEditorKey("multivalue-editors/move-up", KeyCode.UP,
			KeyCombination.ALT_DOWN);
	private final KeyCombination kcMoveDown = loadEditorKey("multivalue-editors/move-down", KeyCode.DOWN,
			KeyCombination.ALT_DOWN);
	private final KeyCombination kcDialog = loadEditorKey("multivalue-editors/dialog", KeyCode.ENTER,
			KeyCombination.ALT_DOWN);
	private final Button addBtn = new Button(null, ImageUtils.getIconView(IconspecUtils.getIconspec("editor/add"))); //$NON-NLS-1$
	private final SplitMenuButton addSplitBtn = new SplitMenuButton();
	private final Button delBtn = new Button(null, ImageUtils.getIconView(IconspecUtils.getIconspec("editor/remove"))); //$NON-NLS-1$
	private final Button editBtn = new Button(null, ImageUtils.getIconView(IconspecUtils.getIconspec("editor/edit"))); //$NON-NLS-1$
	private final Button previewBtn = new Button(null,
			ImageUtils.getIconView(IconspecUtils.getIconspec("editor/preview"))); //$NON-NLS-1$
	private final Button moveUpBtn = new Button(null,
			ImageUtils.getIconView(IconspecUtils.getIconspec("editor/move-up"))); //$NON-NLS-1$
	private final Button moveDownBtn = new Button(null,
			ImageUtils.getIconView(IconspecUtils.getIconspec("editor/move-down"))); //$NON-NLS-1$
	private final Button itemActionBtn = new Button();
	private final KeyCombination kcCopy = loadEditorKey("multivalue-editors/copy", KeyCode.C,
			KeyCombination.SHORTCUT_DOWN);
	private final KeyCombination kcPaste = loadEditorKey("multivalue-editors/paste", KeyCode.V,
			KeyCombination.SHORTCUT_DOWN);
	private final Button copyBtn = new Button(null, ImageUtils.getIconView(IconspecUtils.getIconspec("editor/copy"))); //$NON-NLS-1$
	private final Button pasteBtn = new Button(null, ImageUtils.getIconView(IconspecUtils.getIconspec("editor/paste"))); //$NON-NLS-1$
	private Function<List<V>, String> copyCodec;
	private Function<String, List<V>> pasteCodec;

	private HBox toolbar;
	private Node leadingToolbarNode;
	private List<AddChoice<V>> addItemChoices = null;

	/**
	 * One add-item choice shown in the SplitMenuButton add variant. {@code title}
	 * provides the display text (and optionally a graphic if it also implements
	 * {@link cz.bliksoft.javautils.app.ui.interfaces.IGraphicsProvider}).
	 */
	public record AddChoice<T>(ITitleProvider title, Supplier<T> factory) {
	}

	@SuppressWarnings("unchecked")
	public ListEditor() {
		this((IValueEditorProvider<V>) ValueEditorFactory.stringProvider());
	}

	public ListEditor(IValueEditorProvider<V> provider) {
		valueProvider.set(provider);
		setSpacing(4);

		Label titleLabel = new Label();
		titleLabel.getStyleClass().add("ui-title");
		titleLabel.textProperty().bind(title);
		titleLabel.managedProperty().bind(title.isNotEmpty());
		titleLabel.visibleProperty().bind(title.isNotEmpty());

		table = new TableView<>(entries);
		table.setEditable(true);
		table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
		table.setPrefHeight(100);
		table.setPlaceholder(new Label(""));
		VBox.setVgrow(table, Priority.ALWAYS);
		hideTableHeader(table);

		valCol.setEditable(true);
		valCol.setCellValueFactory(r -> r.getValue().value);
		valCol.setCellFactory(col -> new ListValueCell<>(valueProvider.get()));
		table.getColumns().add(valCol);

		valueProvider.addListener((obs, o, n) -> {
			table.refresh();
			updateEditButton();
		});

		table.getSelectionModel().selectedItemProperty().addListener((obs, o, n) -> {
			selectedItem.set(n != null ? n.value.get() : null);
			updateEditButton();
			updateRemoveButton();
		});
		removable.addListener((obs, o, n) -> updateRemoveButton());

		addBtn.setFocusTraversable(false);
		addBtn.setTooltip(new Tooltip(withShortcut(BSAppJFXMessages.getString("editor.button.add"), kcAdd)));

		addSplitBtn.setGraphic(ImageUtils.getIconView(IconspecUtils.getIconspec("editor/add"))); //$NON-NLS-1$
		addSplitBtn.setFocusTraversable(false);
		addSplitBtn.setTooltip(new Tooltip(withShortcut(BSAppJFXMessages.getString("editor.button.add"), kcAdd) + " · "
				+ withShortcut(BSAppJFXMessages.getString("editor.button.addMenu"), kcAddMenu)));
		addSplitBtn.setVisible(false);
		addSplitBtn.setManaged(false);

		delBtn.setFocusTraversable(false);
		delBtn.setTooltip(new Tooltip(withShortcut(BSAppJFXMessages.getString("editor.button.remove"), kcRemove)));
		delBtn.disableProperty().bind(removeAllowed.not());

		editBtn.setFocusTraversable(false);
		updateEditButtonTooltip();
		editBtn.setVisible(false);
		editBtn.setManaged(false);
		editBtn.setOnAction(e -> {
			if (editAction != null)
				editAction.run();
			else
				openDialogForSelected();
		});
		editBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());

		previewBtn.setFocusTraversable(false);
		previewBtn
				.setTooltip(new Tooltip(withShortcut(BSAppJFXMessages.getString("editor.button.preview"), kcPreview)));
		previewBtn.setVisible(false);
		previewBtn.setManaged(false);
		previewBtn.setOnAction(e -> firePreview());
		previewBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());

		itemActionBtn.setFocusTraversable(false);
		itemActionBtn.setVisible(false);
		itemActionBtn.setManaged(false);

		moveUpBtn.setFocusTraversable(false);
		moveUpBtn.setTooltip(new Tooltip(withShortcut(BSAppJFXMessages.getString("editor.button.moveUp"), kcMoveUp)));
		moveUpBtn.setVisible(false);
		moveUpBtn.setManaged(false);
		moveUpBtn.setOnAction(e -> moveItem(table.getSelectionModel().getSelectedIndex(),
				table.getSelectionModel().getSelectedIndex() - 1));
		moveUpBtn.disableProperty().bind(table.getSelectionModel().selectedIndexProperty().lessThanOrEqualTo(0));

		moveDownBtn.setFocusTraversable(false);
		moveDownBtn.setTooltip(
				new Tooltip(withShortcut(BSAppJFXMessages.getString("editor.button.moveDown"), kcMoveDown)));
		moveDownBtn.setVisible(false);
		moveDownBtn.setManaged(false);
		moveDownBtn.setOnAction(e -> moveItem(table.getSelectionModel().getSelectedIndex(),
				table.getSelectionModel().getSelectedIndex() + 1));
		moveDownBtn.disableProperty().bind(Bindings.createBooleanBinding(() -> {
			int idx = table.getSelectionModel().getSelectedIndex();
			return idx < 0 || idx >= entries.size() - 1;
		}, table.getSelectionModel().selectedIndexProperty(), entries));

		table.setOnMouseClicked(e -> {
			if (e.getClickCount() == 2 && itemAction != null && table.getSelectionModel().getSelectedItem() != null
					&& (itemAction.enabledProperty() == null || itemAction.enabledProperty().get()))
				itemAction.execute();
		});

		table.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
			if (table.getEditingCell() == null && kcDialog.match(e)) {
				// Checked before the plain-ENTER branch below: Alt+Enter's KeyCode is
				// also ENTER, so this must win the race to force the dialog/edit action
				// even when the value provider also supports inline editing.
				e.consume();
				if (table.getSelectionModel().getSelectedItem() != null) {
					if (editAction != null)
						editAction.run();
					else
						openDialogForSelected();
				}
			} else if (e.getCode() == KeyCode.ENTER && !table.getColumns().contains(valCol)) {
				// no inline-editable column (a TableListEditor): ENTER edits like Alt+Enter
				e.consume();
				if (table.getSelectionModel().getSelectedItem() != null)
					runEditAction();
			} else if (e.getCode() == KeyCode.ENTER) {
				if (table.getEditingCell() == null) {
					// Not editing — consume and start edit on selected row
					e.consume();
					ListEntry<V> sel = table.getSelectionModel().getSelectedItem();
					if (sel != null)
						table.edit(entries.indexOf(sel), valCol);
				}
				// Editing — let the event through to the editor's own filter (commitEdit)
			} else if (table.getEditingCell() == null) {
				if (kcAdd.match(e)) {
					e.consume();
					if (addSplitBtn.isManaged())
						addSplitBtn.fire();
					else
						addBtn.fire();
				} else if (kcAddMenu.match(e)) {
					if (addSplitBtn.isManaged()) {
						e.consume();
						addSplitBtn.show();
					}
				} else if (kcRemove.match(e)) {
					e.consume();
					delBtn.fire();
				} else if (copyCodec != null && kcCopy.match(e)) {
					e.consume();
					copySelected();
				} else if (copyCodec != null && kcPaste.match(e)) {
					e.consume();
					paste();
				} else if (kcPreview.match(e) && previewAction != null
						&& table.getSelectionModel().getSelectedItem() != null) {
					e.consume();
					firePreview();
				} else if (orderingEnabled && kcMoveUp.match(e)
						&& table.getSelectionModel().getSelectedItem() != null) {
					e.consume();
					moveUpBtn.fire();
				} else if (orderingEnabled && kcMoveDown.match(e)
						&& table.getSelectionModel().getSelectedItem() != null) {
					e.consume();
					moveDownBtn.fire();
				}
			}
		});

		addAction = () -> {
			if (addItemSupplier != null) {
				insertNewItem(addItemSupplier.get());
			} else {
				ListEntry<V> entry = new ListEntry<>(null);
				entries.add(newItemIndex(), entry);
				table.getSelectionModel().select(entry);
				table.scrollTo(entry);
				table.requestFocus();
				javafx.application.Platform.runLater(() -> table.edit(entries.indexOf(entry), valCol));
			}
		};
		addBtn.setOnAction(e -> {
			if (addAction != null)
				addAction.run();
		});
		removeAction = this::removeSelected;
		delBtn.setOnAction(e -> {
			if (removeAction != null)
				removeAction.run();
		});

		Region spacer = new Region();
		HBox.setHgrow(spacer, Priority.ALWAYS);
		copyBtn.setFocusTraversable(false);
		copyBtn.setTooltip(new Tooltip(withShortcut(BSAppJFXMessages.getString("editor.button.copy"), kcCopy)));
		copyBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
		copyBtn.setOnAction(e -> copySelected());
		pasteBtn.setFocusTraversable(false);
		pasteBtn.setTooltip(new Tooltip(withShortcut(BSAppJFXMessages.getString("editor.button.paste"), kcPaste)));
		pasteBtn.setOnAction(e -> paste());
		setCopyPaste(null, null);

		toolbar = new HBox(4, titleLabel, spacer, addBtn, addSplitBtn, delBtn, moveUpBtn, moveDownBtn, copyBtn,
				pasteBtn, editBtn, itemActionBtn, previewBtn);
		toolbar.setAlignment(Pos.CENTER_LEFT);

		getChildren().addAll(toolbar, table);

		entries.addListener((ListChangeListener<ListEntry<V>>) change -> {
			if (suppressEntrySync)
				return;
			while (change.next()) {
				if (change.wasPermutated()) {
					for (int i = change.getFrom(); i < change.getTo(); i++)
						items.set(i, entries.get(i).value.get());
				} else {
					int from = change.getFrom();
					for (ListEntry<V> e : change.getRemoved()) {
						ChangeListener<V> l = entryValueListeners.remove(e);
						if (l != null)
							e.value.removeListener(l);
						items.remove(from);
					}
					int i = 0;
					for (ListEntry<V> e : change.getAddedSubList()) {
						items.add(from + i, e.value.get());
						ListEntry<V> cap = e;
						ChangeListener<V> l = (obs, o, n) -> {
							int j = entries.indexOf(cap);
							if (j >= 0)
								items.set(j, n);
							if (table.getSelectionModel().getSelectedItem() == cap)
								updateRemoveButton();
						};
						entryValueListeners.put(e, l);
						e.value.addListener(l);
						i++;
					}
				}
			}
		});
	}

	// ---- Internal helpers ----

	private void updateRemoveButton() {
		ListEntry<V> sel = table.getSelectionModel().getSelectedItem();
		Predicate<? super V> test = removable.get();
		removeAllowed.set(sel != null && (test == null || test.test(sel.value.get())));
	}

	/** Runs the edit action, or the value provider's dialog without one. */
	void runEditAction() {
		if (editAction != null)
			editAction.run();
		else
			openDialogForSelected();
	}

	/** @return the table, for a subclass that configures its columns */
	TableView<ListEntry<V>> table() {
		return table;
	}

	/** @return the single inline-editable column */
	TableColumn<ListEntry<V>, V> valueColumn() {
		return valCol;
	}

	private void insertNewItem(V item) {
		insertNewItem(newItemIndex(), item);
	}

	/**
	 * Where the add button puts a new item: right after the selected one with
	 * {@link #setInsertAfterSelection}, else (or with nothing selected) at the end.
	 */
	private int newItemIndex() {
		int selected = insertAfterSelection ? getSelectedIndex() : -1;
		return selected >= 0 ? selected + 1 : entries.size();
	}

	private void insertNewItem(int index, V item) {
		if (item == null)
			return;
		ListEntry<V> entry = new ListEntry<>(item);
		entries.add(Math.max(0, Math.min(index, entries.size())), entry);
		table.getSelectionModel().select(entry);
		table.scrollTo(entry);
		table.requestFocus();
	}

	private void updateAddButton() {
		if (!addEnabled) {
			addBtn.setVisible(false);
			addBtn.setManaged(false);
			addSplitBtn.setVisible(false);
			addSplitBtn.setManaged(false);
			return;
		}
		if (addItemChoices == null || addItemChoices.isEmpty()) {
			addSplitBtn.setVisible(false);
			addSplitBtn.setManaged(false);
			addBtn.setVisible(true);
			addBtn.setManaged(true);
			return;
		}
		if (addItemChoices.size() == 1) {
			AddChoice<V> choice = addItemChoices.get(0);
			addBtn.setOnAction(e -> insertNewItem(choice.factory().get()));
			addSplitBtn.setVisible(false);
			addSplitBtn.setManaged(false);
			addBtn.setVisible(true);
			addBtn.setManaged(true);
			return;
		}
		AddChoice<V> first = addItemChoices.get(0);
		addSplitBtn.setText(choiceTitle(first));
		addSplitBtn.setGraphic(choiceGraphic(first));
		addSplitBtn.setOnAction(e -> insertNewItem(first.factory().get()));
		addSplitBtn.getItems().clear();
		for (int i = 1; i < addItemChoices.size(); i++) {
			AddChoice<V> choice = addItemChoices.get(i);
			MenuItem menuItem = new MenuItem(choiceTitle(choice), choiceGraphic(choice));
			menuItem.setOnAction(e -> insertNewItem(choice.factory().get()));
			addSplitBtn.getItems().add(menuItem);
		}
		addBtn.setVisible(false);
		addBtn.setManaged(false);
		addSplitBtn.setVisible(true);
		addSplitBtn.setManaged(true);
	}

	private static String choiceTitle(AddChoice<?> choice) {
		return choice.title().getTitle();
	}

	private static javafx.scene.Node choiceGraphic(AddChoice<?> choice) {
		var obs = choice.title().graphicProperty();
		return obs != null ? obs.getValue() : null;
	}

	// ---- Public API ----

	/**
	 * When set, the add button calls this supplier instead of inserting a null
	 * entry. Return {@code null} from the supplier to cancel the add (nothing is
	 * inserted).
	 * <p>
	 * Ignored when {@link #setAddItemChoices} has been configured.
	 */
	public void setAddItemSupplier(Supplier<V> supplier) {
		addItemSupplier = supplier;
	}

	/**
	 * Configures the add button as a {@link SplitMenuButton} offering multiple item
	 * types. When {@code choices} has exactly one entry the plain add button is
	 * kept; with two or more entries the first choice becomes the split button's
	 * primary action and the rest appear as menu items.
	 * <p>
	 * Pass {@code null} or an empty list to revert to the default plain add button.
	 */
	public void setAddItemChoices(List<AddChoice<V>> choices) {
		addItemChoices = choices;
		updateAddButton();
	}

	/**
	 * Sets the action run by the add button, replacing the default (insert a new
	 * item via {@link #setAddItemSupplier} or a blank entry). Pass {@code null} to
	 * hide the add button entirely, e.g. when the set of items is fixed.
	 * <p>
	 * Has no effect on the choice-driven behavior configured via
	 * {@link #setAddItemChoices}, beyond hiding the button when {@code null}.
	 */
	public void setAddAction(Runnable action) {
		addAction = action;
		addEnabled = action != null;
		updateAddButton();
	}

	/**
	 * Sets the action run by the remove button, replacing the default
	 * ({@link #removeSelected()}). A custom action that only adds something, such
	 * as a confirmation, calls {@link #removeSelected()} itself. Pass {@code null}
	 * to hide the remove button entirely, e.g. when the set of items is fixed.
	 * <p>
	 * The button (and the remove key) is disabled while the selected item is not
	 * {@link #setRemovable removable}, whatever the action.
	 */
	public void setRemoveAction(Runnable action) {
		removeAction = action;
		delBtn.setVisible(action != null);
		delBtn.setManaged(action != null);
	}

	/**
	 * Sets the action run by the Edit button, replacing the default (open the value
	 * provider's dialog for the selected item). Pass {@code null} to revert to the
	 * default: the button then auto-shows/hides based on whether the selected
	 * item's provider {@link IValueEditorProvider#supportsDialog() supports a
	 * dialog}, matching {@link #setItemAction} discoverability.
	 */
	public void setEditAction(Runnable action) {
		editAction = action;
		updateEditButtonTooltip();
		if (action != null) {
			editBtn.setVisible(true);
			editBtn.setManaged(true);
		} else {
			updateEditButton();
		}
	}

	/**
	 * Decides which items may be removed: the remove button and key are disabled
	 * while the selected item fails the test, and {@link #removeSelected()} refuses
	 * it. {@code null} (the default): every item may be removed.
	 */
	public void setRemovable(Predicate<? super V> test) {
		removable.set(test);
	}

	public ObjectProperty<Predicate<? super V>> removableProperty() {
		return removable;
	}

	/**
	 * Removes the selected row, unless it is not {@link #setRemovable removable}.
	 * {@link #getItems()} follows.
	 *
	 * @return whether a row was removed
	 */
	public boolean removeSelected() {
		ListEntry<V> sel = table.getSelectionModel().getSelectedItem();
		Predicate<? super V> test = removable.get();
		if (sel == null || test != null && !test.test(sel.value.get()))
			return false;
		entries.remove(sel);
		table.requestFocus();
		return true;
	}

	public void setPreviewAction(Runnable action) {
		previewAction = action;
		previewBtn.setVisible(action != null);
		previewBtn.setManaged(action != null);
	}

	/**
	 * Binds an {@link IUIAction} as the primary item action, triggered by
	 * double-clicking a row or pressing the item-action button that appears in the
	 * toolbar when this is set. Pass {@code null} to remove.
	 */
	public void setItemAction(IUIAction action) {
		itemActionBtn.disableProperty().unbind();
		itemAction = action;
		if (action == null) {
			itemActionBtn.setVisible(false);
			itemActionBtn.setManaged(false);
			return;
		}
		itemActionBtn.setOnAction(e -> action.execute());
		if (action instanceof IIconSpecPropertyProvider p)
			IconBinder.bindToolbarIcon(itemActionBtn, p, IconspecUtils.getIconspecSize("edit-button-size", 16));
		else if (action.textProperty() != null)
			itemActionBtn.textProperty().bind(action.textProperty());
		if (action.textProperty() != null) {
			Tooltip tt = new Tooltip();
			tt.textProperty().bind(action.textProperty());
			itemActionBtn.setTooltip(tt);
		}
		var notSelected = table.getSelectionModel().selectedItemProperty().isNull();
		itemActionBtn.disableProperty()
				.bind(action.enabledProperty() != null ? notSelected.or(Bindings.not(action.enabledProperty()))
						: notSelected);
		itemActionBtn.setVisible(true);
		itemActionBtn.setManaged(true);
	}

	/**
	 * Returns a binding that evaluates to the preferred height needed to show all
	 * current items without scrolling (toolbar height + row heights + spacing).
	 * Bind this to {@code prefHeightProperty()} when the editor should size itself
	 * to content rather than fill available space.
	 */
	public DoubleBinding prefHeightForContent() {
		return Bindings.createDoubleBinding(() -> {
			double cellH = table.getFixedCellSize() > 0 ? table.getFixedCellSize() : DEFAULT_CELL_HEIGHT;
			double tableH = entries.size() * cellH + 2; // +2 for border
			return toolbar.prefHeight(-1) + getSpacing() + tableH;
		}, entries);
	}

	private void firePreview() {
		if (previewAction != null)
			previewAction.run();
	}

	/**
	 * Opens the value provider's dialog for the selected item directly, skipping
	 * inline editing. No-op when nothing is selected or the provider doesn't
	 * {@link IValueEditorProvider#supportsDialog() support a dialog}.
	 */
	private void openDialogForSelected() {
		IValueEditorProvider<V> provider = valueProvider.get();
		if (provider == null || !provider.supportsDialog())
			return;
		ListEntry<V> sel = table.getSelectionModel().getSelectedItem();
		if (sel == null)
			return;
		Window owner = BSAppUI.getDialogOwner(this);
		ObjectProperty<V> prop = new SimpleObjectProperty<>(sel.value.get());
		provider.showDialog(owner, prop);
		sel.value.set(prop.get());
	}

	/**
	 * Recomputes the Edit button's auto visibility (no-op when a custom
	 * {@link #setEditAction} is set).
	 */
	private void updateEditButton() {
		if (editAction != null)
			return;
		ListEntry<V> sel = table.getSelectionModel().getSelectedItem();
		IValueEditorProvider<V> provider = valueProvider.get();
		boolean show = sel != null && provider != null && provider.supportsDialog();
		editBtn.setVisible(show);
		editBtn.setManaged(show);
	}

	private void updateEditButtonTooltip() {
		// Alt+Enter now triggers editAction too (see the kcDialog handler above), so
		// the shortcut hint applies regardless of whether a custom editAction is set.
		editBtn.setTooltip(new Tooltip(withShortcut(BSAppJFXMessages.getString("editor.button.edit"), kcDialog)));
	}

	private static KeyCombination loadEditorKey(String key, KeyCode fallback) {
		KeyCombination kc = ShortcutFileLoader.loadFromKeyBindings(key);
		return kc != null ? kc : new KeyCodeCombination(fallback);
	}

	private static KeyCombination loadEditorKey(String key, KeyCode fallback, KeyCombination.Modifier... modifiers) {
		KeyCombination kc = ShortcutFileLoader.loadFromKeyBindings(key);
		return kc != null ? kc : new KeyCodeCombination(fallback, modifiers);
	}

	private static String withShortcut(String text, KeyCombination kc) {
		String keys = kc.getDisplayText();
		return keys == null || keys.isBlank() ? text : text + " (" + keys + ")";
	}

	/**
	 * {@code true}: the add button (and its choices) inserts the new item right
	 * after the selected one - at the end when nothing is selected; {@code false}
	 * (default): always at the end.
	 */
	public void setInsertAfterSelection(boolean insertAfterSelection) {
		this.insertAfterSelection = insertAfterSelection;
	}

	/** Whether the items can be reordered, see {@link #setOrderingEnabled}. */
	public boolean isOrderingEnabled() {
		return orderingEnabled;
	}

	public void setOrderingEnabled(boolean enabled) {
		orderingEnabled = enabled;
		moveUpBtn.setVisible(enabled);
		moveUpBtn.setManaged(enabled);
		moveDownBtn.setVisible(enabled);
		moveDownBtn.setManaged(enabled);
		if (enabled) {
			installDragAndDrop();
		} else {
			table.setRowFactory(null);
		}
	}

	private void moveItem(int from, int to) {
		if (from == to || from < 0 || to < 0 || to >= entries.size())
			return;
		suppressEntrySync = true;
		ListEntry<V> entry = entries.remove(from);
		entries.add(to, entry);
		suppressEntrySync = false;
		// one change of the items, so a listener never sees the item missing
		List<V> moved = new java.util.ArrayList<>(items);
		moved.add(to, moved.remove(from));
		items.setAll(moved);
		table.getSelectionModel().select(to);
		table.scrollTo(to);
	}

	private void installDragAndDrop() {
		table.setRowFactory(tv -> {
			TableRow<ListEntry<V>> row = new TableRow<>();
			row.setOnDragDetected(e -> {
				if (!row.isEmpty()) {
					Dragboard db = row.startDragAndDrop(TransferMode.MOVE);
					ClipboardContent cc = new ClipboardContent();
					cc.putString(Integer.toString(row.getIndex()));
					db.setContent(cc);
					e.consume();
				}
			});
			row.setOnDragOver(e -> {
				if (e.getGestureSource() != row && e.getDragboard().hasString()) {
					e.acceptTransferModes(TransferMode.MOVE);
				}
				e.consume();
			});
			row.setOnDragDropped(e -> {
				Dragboard db = e.getDragboard();
				if (db.hasString()) {
					int from = Integer.parseInt(db.getString());
					int to = row.isEmpty() ? entries.size() - 1 : row.getIndex();
					moveItem(from, to);
					e.setDropCompleted(true);
				}
				e.consume();
			});
			return row;
		});
	}

	/** Forces all visible cells to re-render with their current values. */
	public void refresh() {
		table.refresh();
	}

	public void loadFrom(Collection<? extends V> source) {
		entries.clear();
		if (source != null)
			source.forEach(v -> entries.add(new ListEntry<>(v)));
	}

	public ObservableList<V> getItems() {
		return items;
	}

	public ReadOnlyObjectProperty<V> selectedItemProperty() {
		return selectedItem.getReadOnlyProperty();
	}

	public V getSelectedItem() {
		return selectedItem.get();
	}

	public void setSelectedItem(V item) {
		entries.stream().filter(e -> Objects.equals(e.value.get(), item)).findFirst()
				.ifPresent(e -> table.getSelectionModel().select(e));
	}

	public StringProperty titleProperty() {
		return title;
	}

	public String getTitle() {
		return title.get();
	}

	public void setTitle(String t) {
		title.set(t);
	}

	/** Appends {@code item} (always at the end) and selects it. */
	public void addItem(V item) {
		insertNewItem(entries.size(), item);
	}

	/**
	 * Enables copy/paste of items through the system clipboard - toolbar buttons
	 * plus the {@code multivalue-editors/copy}/{@code paste} key bindings (Ctrl+C/
	 * Ctrl+V by default) - e.g. for cloning an item to then modify it slightly.
	 * Paste inserts right after the selected item. {@code toText} turns the copied
	 * items (currently the single selected one) into clipboard text;
	 * {@code fromText} parses clipboard text back into items, returning
	 * {@code null} or an empty list for text it doesn't recognize (paste is then a
	 * no-op). A text format rather than an in-memory copy, so a copy survives e.g.
	 * switching documents, or even applications. Pass {@code null}s to disable (the
	 * default).
	 */
	public void setCopyPaste(Function<List<V>, String> toText, Function<String, List<V>> fromText) {
		copyCodec = toText;
		pasteCodec = fromText;
		boolean enabled = toText != null && fromText != null;
		copyBtn.setVisible(enabled);
		copyBtn.setManaged(enabled);
		pasteBtn.setVisible(enabled);
		pasteBtn.setManaged(enabled);
	}

	private void copySelected() {
		V item = getSelectedItem();
		if (item == null || copyCodec == null)
			return;
		String text = copyCodec.apply(List.of(item));
		if (text == null)
			return;
		ClipboardContent content = new ClipboardContent();
		content.putString(text);
		Clipboard.getSystemClipboard().setContent(content);
	}

	private void paste() {
		if (pasteCodec == null)
			return;
		List<V> items = pasteCodec.apply(Clipboard.getSystemClipboard().getString());
		if (items == null)
			return;
		int index = getSelectedIndex() + 1;
		for (V item : items)
			insertNewItem(index++, item);
	}

	/**
	 * Inserts {@code item} at {@code index} (clamped to the list bounds - e.g.
	 * {@code getSelectedIndex() + 1} for "right after the selection", which is
	 * {@code 0} with nothing selected) and selects it, like {@link #addItem}.
	 */
	public void insertItem(int index, V item) {
		insertNewItem(index, item);
	}

	/**
	 * Updates the value of the currently selected entry without changing the
	 * selection. Also refreshes {@link #selectedItem} directly - it's a cached
	 * snapshot taken when {@code table}'s own selection changes (see the
	 * {@code selectedItemProperty()} listener in the constructor), which does
	 * <em>not</em> fire just because the selected row's own value property changed
	 * in place, so without this a caller reading {@link #getSelectedItem} shortly
	 * after calling this would still see the value from <em>before</em> this call -
	 * stale by exactly the edit it just made.
	 */
	public void updateSelectedItem(V newValue) {
		ListEntry<V> sel = table.getSelectionModel().getSelectedItem();
		if (sel != null) {
			sel.value.set(newValue);
			selectedItem.set(newValue);
		}
	}

	/**
	 * Returns the zero-based index of the currently selected row, or {@code -1} if
	 * nothing is selected.
	 */
	public int getSelectedIndex() {
		return table.getSelectionModel().getSelectedIndex();
	}

	public void setLeadingToolbarNode(Node node) {
		if (leadingToolbarNode != null)
			toolbar.getChildren().remove(leadingToolbarNode);
		leadingToolbarNode = node;
		if (node != null)
			toolbar.getChildren().add(2, node);
	}

	public ObjectProperty<IValueEditorProvider<V>> valueProviderProperty() {
		return valueProvider;
	}

	private void hideTableHeader(TableView<?> table) {
		table.skinProperty().addListener((obs, o, n) -> {
			if (n != null && !tableHeaderShown) {
				javafx.scene.Node header = table.lookup("TableHeaderRow");
				if (header instanceof Region r) {
					r.setVisible(false);
					r.setManaged(false);
					r.setMinHeight(0);
					r.setPrefHeight(0);
					r.setMaxHeight(0);
				}
			}
		});
	}
}
