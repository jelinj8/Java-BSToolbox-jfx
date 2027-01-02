package cz.bliksoft.javautils.fx.controls.editors.multivalue;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

import cz.bliksoft.javautils.app.BSAppJFXMessages;
import cz.bliksoft.javautils.app.ui.BSAppUI;
import cz.bliksoft.javautils.app.ui.actions.IconBinder;
import cz.bliksoft.javautils.app.ui.actions.IUIAction;
import cz.bliksoft.javautils.app.ui.actions.ShortcutFileLoader;
import cz.bliksoft.javautils.app.ui.interfaces.IIconSpecPropertyProvider;
import cz.bliksoft.javautils.fx.controls.editors.IValueEditorProvider;
import cz.bliksoft.javautils.fx.controls.editors.ValueEditorFactory;
import javafx.beans.Observable;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.beans.value.ChangeListener;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.ObservableMap;
import javafx.geometry.Pos;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import cz.bliksoft.javautils.fx.tools.IconspecUtils;
import cz.bliksoft.javautils.fx.tools.ImageUtils;

/**
 * Reusable key/value table editor with optional typed property registry.
 *
 * <p>
 * When a {@link #propertyRegistryProperty() propertyRegistry} is set, the key
 * column restricts selection to the defined property names using a codebook
 * popup. The value column editor is resolved per key type via
 * {@link cz.bliksoft.javautils.fx.controls.editors.ValueEditorFactory} - as a
 * String-bridged editor by default, or as a genuinely typed one when
 * constructed with {@code typedValueMode = true} (see
 * {@link #KeyValueEditor(boolean)}).
 *
 * <p>
 * The {@link #getValues() values} map is a live {@link ObservableMap} that
 * updates as the user edits, suitable for binding validation state.
 *
 * @param <V> the type of values in the map
 */
public class KeyValueEditor<V> extends VBox {

	private final StringProperty title = new SimpleStringProperty();
	private final ObjectProperty<Map<String, Class<?>>> propertyRegistry = new SimpleObjectProperty<>();
	private final ObjectProperty<IValueEditorProvider<V>> defaultValueProvider = new SimpleObjectProperty<>();
	private final Map<Class<?>, IValueEditorProvider<V>> typeProviders = new HashMap<>();
	private final Map<String, IValueEditorProvider<V>> keyProviders = new HashMap<>();
	private final SimpleBooleanProperty keysRestrictedToRegistry = new SimpleBooleanProperty(true);
	private final SimpleBooleanProperty inlineEditing = new SimpleBooleanProperty(true);

	private final ObservableMap<String, V> values = FXCollections.observableHashMap();

	private final ObservableList<KVEntry<V>> entries = FXCollections
			.observableArrayList(entry -> new Observable[] { entry.key, entry.value });

	private final Map<KVEntry<V>, ChangeListener<?>[]> entryListeners = new IdentityHashMap<>();

	private final ReadOnlyObjectWrapper<V> selectedValue = new ReadOnlyObjectWrapper<>();
	private final ReadOnlyStringWrapper selectedKey = new ReadOnlyStringWrapper();

	private Runnable editAction = null;
	private Runnable previewAction = null;
	private IUIAction itemAction = null;

	private final KeyCombination kcAdd = loadEditorKey("multivalue-editors/add", KeyCode.INSERT);
	private final KeyCombination kcRemove = loadEditorKey("multivalue-editors/remove", KeyCode.DELETE);
	private final KeyCombination kcPreview = loadEditorKey("multivalue-editors/preview", KeyCode.F3);
	private final KeyCombination kcDialog = loadEditorKey("multivalue-editors/dialog", KeyCode.ENTER,
			KeyCombination.ALT_DOWN);
	private final KeyCombination kcMoveUp = loadEditorKey("multivalue-editors/move-up", KeyCode.UP,
			KeyCombination.ALT_DOWN);
	private final KeyCombination kcMoveDown = loadEditorKey("multivalue-editors/move-down", KeyCode.DOWN,
			KeyCombination.ALT_DOWN);

	private final Button addBtn = new Button(null, ImageUtils.getIconView(IconspecUtils.getIconspec("editor/add"))); //$NON-NLS-1$
	private final Button delBtn = new Button(null, ImageUtils.getIconView(IconspecUtils.getIconspec("editor/remove"))); //$NON-NLS-1$
	private final Button editBtn = new Button(null, ImageUtils.getIconView(IconspecUtils.getIconspec("editor/edit"))); //$NON-NLS-1$
	private final Button previewBtn = new Button(null,
			ImageUtils.getIconView(IconspecUtils.getIconspec("editor/preview"))); //$NON-NLS-1$
	private final Button moveUpBtn = new Button(null,
			ImageUtils.getIconView(IconspecUtils.getIconspec("editor/move-up"))); //$NON-NLS-1$
	private final Button moveDownBtn = new Button(null,
			ImageUtils.getIconView(IconspecUtils.getIconspec("editor/move-down"))); //$NON-NLS-1$
	private final Button itemActionBtn = new Button();

	private TableView<KVEntry<V>> table;
	private HBox toolbar;
	private Node leadingToolbarNode;
	private Runnable addAction;
	private Runnable removeAction;
	/** Whether a row may be removed, by its key; {@code null}: every row. */
	private final ObjectProperty<Predicate<String>> removable = new SimpleObjectProperty<>();
	/** What the key cells show after the key; {@code null}: nothing. */
	private final ObjectProperty<Function<String, Node>> keyGraphic = new SimpleObjectProperty<>();
	/** The tooltips of the key cells; {@code null}: none. */
	private final ObjectProperty<Function<String, String>> keyTooltip = new SimpleObjectProperty<>();
	private final SimpleBooleanProperty removeAllowed = new SimpleBooleanProperty();
	private boolean orderingEnabled = false;
	private boolean toolbarDialogButton = true;
	private boolean suppressEntrySync = false;
	private final SimpleBooleanProperty keysEditable = new SimpleBooleanProperty(true);
	private final boolean typedValueMode;

	public KeyValueEditor() {
		this(null, false);
	}

	/**
	 * @param typedValueMode when {@code true}, a registry-declared type resolves to
	 *                       a real typed editor
	 *                       ({@link ValueEditorFactory#forType}) instead of a
	 *                       String-bridged one
	 *                       ({@link ValueEditorFactory#forStringType}) - use this
	 *                       when {@code V} is not {@link String} and the map's
	 *                       values are genuinely typed (e.g.
	 *                       {@code Map<String,Object>}).
	 */
	public KeyValueEditor(boolean typedValueMode) {
		this(null, typedValueMode);
	}

	public KeyValueEditor(IValueEditorProvider<V> defaultProvider) {
		this(defaultProvider, false);
	}

	@SuppressWarnings("unchecked")
	public KeyValueEditor(IValueEditorProvider<V> defaultProvider, boolean typedValueMode) {
		this.typedValueMode = typedValueMode;
		if (defaultProvider != null)
			defaultValueProvider.set(defaultProvider);

		setSpacing(4);

		Label titleLabel = new Label();
		titleLabel.getStyleClass().add("ui-title");
		titleLabel.textProperty().bind(title);
		titleLabel.managedProperty().bind(title.isNotEmpty());
		titleLabel.visibleProperty().bind(title.isNotEmpty());

		table = new TableView<>(entries);
		table.setEditable(true);
		table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
		table.setPrefHeight(120);
		VBox.setVgrow(table, Priority.ALWAYS);
		hideTableHeader(table);

		// valCol must be declared first so the keyCol cell-factory lambda can capture
		// it.
		TableColumn<KVEntry<V>, V> valCol = new TableColumn<>();
		valCol.setEditable(true);
		valCol.setCellValueFactory(r -> r.getValue().value);
		valCol.setCellFactory(col -> new ValueTableCell<>(propertyRegistry, defaultValueProvider, typeProviders,
				keyProviders, inlineEditing));

		TableColumn<KVEntry<V>, String> keyCol = new TableColumn<>();
		keyCol.setEditable(true);
		keyCol.setCellValueFactory(r -> r.getValue().key);
		keyCol.setCellFactory(
				col -> new KeyTableCell<>(propertyRegistry, keysRestrictedToRegistry, valCol, keysEditable,
						keyGraphic, keyTooltip));

		table.getColumns().addAll(keyCol, valCol);

		table.getSelectionModel().selectedItemProperty().addListener((obs, o, n) -> {
			selectedValue.set(n != null ? n.value.get() : null);
			selectedKey.set(n != null ? n.key.get() : null);
			updateEditButton(n);
			updateRemoveButton();
		});
		removable.addListener((obs, o, n) -> updateRemoveButton());

		addBtn.setFocusTraversable(false);
		addBtn.setTooltip(new Tooltip(withShortcut(BSAppJFXMessages.getString("editor.button.add"), kcAdd)));
		delBtn.setFocusTraversable(false);
		delBtn.setTooltip(new Tooltip(withShortcut(BSAppJFXMessages.getString("editor.button.remove"), kcRemove)));
		delBtn.disableProperty().bind(removeAllowed.not());

		editBtn.setFocusTraversable(false);
		editBtn.setTooltip(new Tooltip(BSAppJFXMessages.getString("editor.button.edit")));
		editBtn.setVisible(false);
		editBtn.setManaged(false);
		editBtn.setOnAction(e -> fireEditAction());
		editBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());

		previewBtn.setFocusTraversable(false);
		previewBtn
				.setTooltip(new Tooltip(withShortcut(BSAppJFXMessages.getString("editor.button.preview"), kcPreview)));
		previewBtn.setVisible(false);
		previewBtn.setManaged(false);
		previewBtn.setOnAction(e -> firePreview());
		previewBtn.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());

		moveUpBtn.setFocusTraversable(false);
		moveUpBtn.setTooltip(new Tooltip(withShortcut(BSAppJFXMessages.getString("editor.button.moveUp"), kcMoveUp)));
		moveUpBtn.setVisible(false);
		moveUpBtn.setManaged(false);
		moveUpBtn.setOnAction(e -> moveEntry(table.getSelectionModel().getSelectedIndex(),
				table.getSelectionModel().getSelectedIndex() - 1));
		moveUpBtn.disableProperty().bind(table.getSelectionModel().selectedIndexProperty().lessThanOrEqualTo(0));

		moveDownBtn.setFocusTraversable(false);
		moveDownBtn.setTooltip(
				new Tooltip(withShortcut(BSAppJFXMessages.getString("editor.button.moveDown"), kcMoveDown)));
		moveDownBtn.setVisible(false);
		moveDownBtn.setManaged(false);
		moveDownBtn.setOnAction(e -> moveEntry(table.getSelectionModel().getSelectedIndex(),
				table.getSelectionModel().getSelectedIndex() + 1));
		moveDownBtn.disableProperty().bind(Bindings.createBooleanBinding(() -> {
			int idx = table.getSelectionModel().getSelectedIndex();
			return idx < 0 || idx >= entries.size() - 1;
		}, table.getSelectionModel().selectedIndexProperty(), entries));

		itemActionBtn.setFocusTraversable(false);
		itemActionBtn.setVisible(false);
		itemActionBtn.setManaged(false);

		addAction = () -> {
			KVEntry<V> entry = new KVEntry<>("", null);
			entries.add(entry);
			table.getSelectionModel().select(entry);
			table.scrollTo(entry);
			table.requestFocus();
			Platform.runLater(() -> table.edit(entries.indexOf(entry), keyCol));
		};
		addBtn.setOnAction(e -> {
			if (addAction != null)
				addAction.run();
		});

		table.setOnMouseClicked(e -> {
			if (e.getClickCount() != 2 || table.getSelectionModel().getSelectedItem() == null)
				return;
			if (itemAction != null && (itemAction.enabledProperty() == null || itemAction.enabledProperty().get())) {
				itemAction.execute();
			} else if (!inlineEditing.get()) {
				fireEditAction();
			} else {
				KVEntry<V> sel = table.getSelectionModel().getSelectedItem();
				IValueEditorProvider<V> provider = resolveProvider(sel.key.get());
				if (provider != null && provider.dialogOnly())
					openDialogForSelected(provider);
			}
		});

		table.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
			if (table.getEditingCell() != null)
				return;
			if (kcDialog.match(e)) {
				// Checked before the plain-ENTER branch below: Alt+Enter's KeyCode is
				// also ENTER, so this must win the race to force the dialog even when
				// inline editing is available for the selected row.
				e.consume();
				KVEntry<V> sel = table.getSelectionModel().getSelectedItem();
				if (sel != null) {
					IValueEditorProvider<V> provider = resolveProvider(sel.key.get());
					if (provider != null && provider.supportsDialog())
						openDialogForSelected(provider);
				}
			} else if (e.getCode() == KeyCode.ENTER) {
				e.consume();
				KVEntry<V> sel = table.getSelectionModel().getSelectedItem();
				if (sel == null)
					return;
				if (inlineEditing.get()) {
					String key = sel.key.get();
					IValueEditorProvider<V> provider = resolveProvider(key);
					if (provider != null && provider.dialogOnly()) {
						openDialogForSelected(provider);
					} else {
						int idx = entries.indexOf(sel);
						if (key != null && !key.isBlank())
							table.edit(idx, valCol);
						else
							table.edit(idx, keyCol);
					}
				} else {
					fireEditAction();
				}
			} else if (kcAdd.match(e)) {
				e.consume();
				addBtn.fire();
			} else if (kcRemove.match(e)) {
				e.consume();
				delBtn.fire();
			} else if (kcPreview.match(e) && previewAction != null
					&& table.getSelectionModel().getSelectedItem() != null) {
				e.consume();
				firePreview();
			} else if (orderingEnabled && kcMoveUp.match(e) && table.getSelectionModel().getSelectedItem() != null) {
				e.consume();
				moveUpBtn.fire();
			} else if (orderingEnabled && kcMoveDown.match(e) && table.getSelectionModel().getSelectedItem() != null) {
				e.consume();
				moveDownBtn.fire();
			}
		});
		removeAction = this::removeSelected;
		delBtn.setOnAction(e -> {
			if (removeAction != null)
				removeAction.run();
		});

		Region spacer = new Region();
		HBox.setHgrow(spacer, Priority.ALWAYS);
		toolbar = new HBox(4, titleLabel, spacer, addBtn, delBtn, moveUpBtn, moveDownBtn, editBtn, itemActionBtn,
				previewBtn);
		toolbar.setAlignment(Pos.CENTER_LEFT);

		getChildren().addAll(toolbar, table);

		entries.addListener((ListChangeListener<KVEntry<V>>) change -> {
			if (suppressEntrySync)
				return;
			while (change.next()) {
				if (change.wasPermutated() || change.wasUpdated())
					continue;
				change.getRemoved().forEach(this::detachEntryListeners);
				change.getAddedSubList().forEach(this::attachEntryListeners);
			}
		});
	}

	// ---- Public API ----

	/**
	 * Replaces all rows with {@code source}'s entries, in its iteration order.
	 *
	 * <p>
	 * The rows are swapped in a single list change, and {@link #getValues()} is
	 * only brought in sync <em>after</em> that change has been fully delivered to
	 * every list listener (the table skin included). A {@link #getValues()}
	 * listener therefore never runs in the middle of a list notification - one that
	 * reacts by calling {@code loadFrom} again (directly or through some update
	 * cycle of its owner) used to modify {@code entries} while the table skin was
	 * still to receive the previous, now stale, change, which showed up as
	 * duplicated rows.
	 */
	public void loadFrom(Map<String, V> source) {
		List<KVEntry<V>> fresh = new ArrayList<>();
		if (source != null)
			source.forEach((k, v) -> fresh.add(new KVEntry<>(k, v)));
		List<KVEntry<V>> old = new ArrayList<>(entries);
		suppressEntrySync = true;
		try {
			entries.setAll(fresh);
		} finally {
			suppressEntrySync = false;
		}
		old.forEach(this::detachEntryListeners);
		values.clear();
		for (KVEntry<V> entry : fresh) {
			// A values listener may have reloaded again meanwhile - rows that are no
			// longer present must not be (re)attached.
			if (entries.stream().anyMatch(e -> e == entry))
				attachEntryListeners(entry);
		}
	}

	public ObservableMap<String, V> getValues() {
		return values;
	}

	/**
	 * Returns the current key→value map in the table's row/display order — unlike
	 * {@link #getValues()}, whose backing map does not guarantee iteration order.
	 * Use this when insertion order is meaningful (e.g. the first entry acts as a
	 * default elsewhere).
	 */
	public Map<String, V> getOrderedValues() {
		Map<String, V> ordered = new LinkedHashMap<>();
		for (KVEntry<V> entry : entries) {
			String key = entry.key.get();
			if (key != null && !key.isBlank())
				ordered.put(key, entry.value.get());
		}
		return ordered;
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

	/**
	 * Sets the action run by the add button, replacing the default (insert a blank
	 * row and start editing its key). Pass {@code null} to hide the button
	 * entirely, e.g. when the set of keys is fixed.
	 */
	public void setAddAction(Runnable action) {
		addAction = action;
		addBtn.setVisible(action != null);
		addBtn.setManaged(action != null);
	}

	/**
	 * Sets the action run by the remove button, replacing the default
	 * ({@link #removeSelected()}). A custom action that only adds something, such
	 * as a confirmation, calls {@link #removeSelected()} itself: removing a key
	 * from {@link #getValues()} does not remove its row. Pass {@code null} to hide
	 * the button entirely, e.g. when the set of keys is fixed.
	 * <p>
	 * The button (and the remove key) is disabled while the selected row is not
	 * {@link #setRemovable removable}, whatever the action.
	 */
	public void setRemoveAction(Runnable action) {
		removeAction = action;
		delBtn.setVisible(action != null);
		delBtn.setManaged(action != null);
	}

	/**
	 * Sets the action run by the toolbar edit button. Pass {@code null} to hide it.
	 * When {@link #inlineEditingProperty() inlineEditing} is {@code false}, this
	 * action is also invoked on ENTER if the selected row's provider does not
	 * support a dialog.
	 */
	public void setEditAction(Runnable action) {
		editAction = action;
		editBtn.setVisible(action != null);
		editBtn.setManaged(action != null);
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
	 * Controls whether the key column can be edited. Set to {@code false} when the
	 * set of keys is fixed and only the values may be edited.
	 */
	public void setKeysEditable(boolean editable) {
		keysEditable.set(editable);
	}

	/**
	 * Controls whether the toolbar edit button appears for a selected row whose
	 * value editor supports a dialog (default {@code true}). Turn it off when the
	 * toolbar is otherwise empty: it then only exists while such a row is selected,
	 * so moving the selection between row kinds shows/hides the whole toolbar and
	 * shifts the table under the pointer. The dialog stays reachable via the inline
	 * editor's own button and Alt+Enter.
	 */
	public void setToolbarDialogButtonEnabled(boolean enabled) {
		toolbarDialogButton = enabled;
		updateEditButton(table.getSelectionModel().getSelectedItem());
	}

	/**
	 * Sets what the key column shows after a key, such as badges of the property:
	 * called with the key for each shown cell, it returns a new node each time, or
	 * {@code null} for the key alone. {@code null} (the default): keys alone.
	 */
	public void setKeyGraphic(Function<String, Node> factory) {
		keyGraphic.set(factory);
		table.refresh();
	}

	/**
	 * Sets what the tooltip of a key cell says, such as a description of the key.
	 * The factory is called with the key; {@code null} or an empty text is no
	 * tooltip. {@code null} (the default): no tooltips.
	 */
	public void setKeyTooltip(Function<String, String> factory) {
		keyTooltip.set(factory);
		table.refresh();
	}

	public void setPreviewAction(Runnable action) {
		previewAction = action;
		previewBtn.setVisible(action != null);
		previewBtn.setManaged(action != null);
	}

	/**
	 * Controls whether values can be edited inline in cells. When {@code false},
	 * per-cell edit buttons are hidden and ENTER/double-click delegates to the
	 * provider's dialog (if supported) or the configured
	 * {@link #setEditAction(Runnable) editAction}. Default is {@code true}.
	 */
	public SimpleBooleanProperty inlineEditingProperty() {
		return inlineEditing;
	}

	public void setInlineEditing(boolean value) {
		inlineEditing.set(value);
	}

	public boolean isInlineEditing() {
		return inlineEditing.get();
	}

	public ReadOnlyObjectProperty<V> selectedValueProperty() {
		return selectedValue.getReadOnlyProperty();
	}

	public V getSelectedValue() {
		return selectedValue.get();
	}

	/**
	 * The key of the selected entry (changes with the selection - also between
	 * entries of the same value, unlike {@link #selectedValueProperty()}).
	 */
	public ReadOnlyStringProperty selectedKeyProperty() {
		return selectedKey.getReadOnlyProperty();
	}

	/**
	 * Decides which rows may be removed, by their key: the remove button and key
	 * are disabled while the selected row fails the test, and
	 * {@link #removeSelected()} refuses it. {@code null} (the default): every row
	 * may be removed.
	 */
	public void setRemovable(Predicate<String> test) {
		removable.set(test);
	}

	public ObjectProperty<Predicate<String>> removableProperty() {
		return removable;
	}

	/**
	 * Removes the selected row, unless it is not {@link #setRemovable removable}.
	 * Its key leaves {@link #getValues()}.
	 *
	 * @return whether a row was removed
	 */
	public boolean removeSelected() {
		KVEntry<V> sel = table.getSelectionModel().getSelectedItem();
		Predicate<String> test = removable.get();
		if (sel == null || test != null && !test.test(sel.key.get()))
			return false;
		entries.remove(sel);
		table.requestFocus();
		return true;
	}

	private void updateRemoveButton() {
		KVEntry<V> sel = table.getSelectionModel().getSelectedItem();
		Predicate<String> test = removable.get();
		removeAllowed.set(sel != null && (test == null || test.test(sel.key.get())));
	}

	public String getSelectedKey() {
		KVEntry<V> sel = table.getSelectionModel().getSelectedItem();
		return sel != null ? sel.key.get() : null;
	}

	/**
	 * Updates the value of the currently selected entry without changing the
	 * selection. Also refreshes {@link #selectedValue} directly - see
	 * {@code ListEditor.updateSelectedItem}'s identical fix/rationale: it's a
	 * cached snapshot that only updates on an actual selection change, not on the
	 * selected row's own value changing in place.
	 */
	public void updateSelectedValue(V newValue) {
		KVEntry<V> sel = table.getSelectionModel().getSelectedItem();
		if (sel != null) {
			sel.value.set(newValue);
			selectedValue.set(newValue);
		}
	}

	/** Forces all visible cells to re-render with their current values. */
	public void refresh() {
		table.refresh();
	}

	public void setPlaceholderText(String text) {
		table.setPlaceholder(new Label(text));
	}

	public void setLeadingToolbarNode(Node node) {
		if (leadingToolbarNode != null)
			toolbar.getChildren().remove(leadingToolbarNode);
		leadingToolbarNode = node;
		if (node != null)
			toolbar.getChildren().add(2, node);
	}

	public ObjectProperty<Map<String, Class<?>>> propertyRegistryProperty() {
		return propertyRegistry;
	}

	/**
	 * Controls how a non-null {@link #propertyRegistryProperty() propertyRegistry}
	 * is used by the key column. When {@code true} (default), keys are restricted
	 * to the registry's names via a codebook popup. When {@code false}, the
	 * registry's names are offered as popup suggestions only — any typed key is
	 * accepted.
	 */
	public SimpleBooleanProperty keysRestrictedToRegistryProperty() {
		return keysRestrictedToRegistry;
	}

	public void setKeysRestrictedToRegistry(boolean value) {
		keysRestrictedToRegistry.set(value);
	}

	public boolean isKeysRestrictedToRegistry() {
		return keysRestrictedToRegistry.get();
	}

	public ObjectProperty<IValueEditorProvider<V>> defaultValueProviderProperty() {
		return defaultValueProvider;
	}

	public Map<Class<?>, IValueEditorProvider<V>> getTypeProviders() {
		return typeProviders;
	}

	/**
	 * Per-key value-editor overrides, consulted before {@link #getTypeProviders()
	 * type providers}. Use to give an individual property its own editor (e.g. a
	 * {@code ValueDefinition} property with a locked output type).
	 */
	public Map<String, IValueEditorProvider<V>> getKeyProviders() {
		return keyProviders;
	}

	/** Whether the rows can be reordered, see {@link #setOrderingEnabled}. */
	public boolean isOrderingEnabled() {
		return orderingEnabled;
	}

	/**
	 * Whether a registry-declared type resolves the value editor, see
	 * {@link #KeyValueEditor(boolean)}.
	 */
	public boolean isTypedValueMode() {
		return typedValueMode;
	}

	/**
	 * Shows/hides the move-up/move-down toolbar buttons (and their Alt+Up/Alt+Down
	 * shortcuts) for reordering rows. Off by default — turn on when row order is
	 * meaningful to the caller (e.g. the first entry acts as a default elsewhere,
	 * see {@link #getOrderedValues()}).
	 */
	public void setOrderingEnabled(boolean enabled) {
		orderingEnabled = enabled;
		moveUpBtn.setVisible(enabled);
		moveUpBtn.setManaged(enabled);
		moveDownBtn.setVisible(enabled);
		moveDownBtn.setManaged(enabled);
	}

	// ---- Internal helpers ----

	private void moveEntry(int from, int to) {
		if (from == to || from < 0 || to < 0 || to >= entries.size())
			return;
		suppressEntrySync = true;
		KVEntry<V> entry = entries.remove(from);
		entries.add(to, entry);
		suppressEntrySync = false;
		table.getSelectionModel().select(to);
		table.scrollTo(to);
	}

	private void fireEditAction() {
		if (editAction != null) {
			editAction.run();
			return;
		}
		KVEntry<V> sel = table.getSelectionModel().getSelectedItem();
		if (sel != null) {
			IValueEditorProvider<V> provider = resolveProvider(sel.key.get());
			if (provider != null && provider.supportsDialog())
				openDialogForSelected(provider);
		}
	}

	private void updateEditButton(KVEntry<V> sel) {
		if (editAction != null)
			return;
		boolean show = false;
		if (sel != null && toolbarDialogButton) {
			IValueEditorProvider<V> provider = resolveProvider(sel.key.get());
			show = provider != null && provider.supportsDialog();
		}
		editBtn.setVisible(show);
		editBtn.setManaged(show);
		editBtn.setTooltip(new Tooltip(withShortcut(BSAppJFXMessages.getString("editor.button.edit"), kcDialog)));
	}

	private void firePreview() {
		if (previewAction != null)
			previewAction.run();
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

	private void openDialogForSelected(IValueEditorProvider<V> provider) {
		KVEntry<V> sel = table.getSelectionModel().getSelectedItem();
		if (sel == null)
			return;
		Window owner = BSAppUI.getDialogOwner(this);
		ObjectProperty<V> prop = new SimpleObjectProperty<>(sel.value.get());
		provider.showDialog(owner, prop);
		sel.value.set(prop.get());
	}

	@SuppressWarnings("unchecked")
	private IValueEditorProvider<V> resolveProvider(String key) {
		if (key != null && !key.isBlank()) {
			IValueEditorProvider<V> keyOverride = keyProviders.get(key);
			if (keyOverride != null)
				return keyOverride;
		}
		Map<String, Class<?>> registry = propertyRegistry.get();
		if (registry != null && key != null && !key.isBlank()) {
			Class<?> type = registry.get(key);
			if (type != null) {
				IValueEditorProvider<V> override = typeProviders.get(type);
				if (override != null)
					return override;
				return (IValueEditorProvider<V>) (typedValueMode ? ValueEditorFactory.forType(type)
						: ValueEditorFactory.forStringType(type));
			}
		}
		IValueEditorProvider<V> def = defaultValueProvider.get();
		if (def != null)
			return def;
		return (IValueEditorProvider<V>) ValueEditorFactory.stringProvider();
	}

	// ---- ObservableMap sync ----

	@SuppressWarnings("unchecked")
	private void attachEntryListeners(KVEntry<V> entry) {
		ChangeListener<String> keyListener = (obs, oldKey, newKey) -> {
			if (oldKey != null && !oldKey.isBlank())
				values.remove(oldKey);
			if (newKey != null && !newKey.isBlank())
				values.put(newKey, entry.value.get());
			if (table.getSelectionModel().getSelectedItem() == entry)
				updateRemoveButton();
		};
		ChangeListener<V> valueListener = (obs, o, n) -> {
			String key = entry.key.get();
			if (key != null && !key.isBlank())
				values.put(key, n);
		};
		entry.key.addListener(keyListener);
		entry.value.addListener(valueListener);
		ChangeListener<?>[] previous = entryListeners.put(entry,
				new ChangeListener<?>[] { keyListener, valueListener });
		if (previous != null) {
			// Already attached (see loadFrom) - keep exactly one pair of listeners.
			entry.key.removeListener((ChangeListener<String>) previous[0]);
			entry.value.removeListener((ChangeListener<V>) previous[1]);
		}

		String key = entry.key.get();
		if (key != null && !key.isBlank())
			values.put(key, entry.value.get());
	}

	private static void hideTableHeader(TableView<?> table) {
		table.skinProperty().addListener((obs, o, n) -> {
			if (n != null) {
				javafx.scene.Node header = table.lookup("TableHeaderRow");
				if (header instanceof javafx.scene.layout.Region r) {
					r.setVisible(false);
					r.setManaged(false);
					r.setMinHeight(0);
					r.setPrefHeight(0);
					r.setMaxHeight(0);
				}
			}
		});
	}

	@SuppressWarnings("unchecked")
	private void detachEntryListeners(KVEntry<V> entry) {
		ChangeListener<?>[] listeners = entryListeners.remove(entry);
		if (listeners != null) {
			entry.key.removeListener((ChangeListener<String>) listeners[0]);
			entry.value.removeListener((ChangeListener<V>) listeners[1]);
		}
		String key = entry.key.get();
		if (key != null && !key.isBlank())
			values.remove(key);
	}
}
