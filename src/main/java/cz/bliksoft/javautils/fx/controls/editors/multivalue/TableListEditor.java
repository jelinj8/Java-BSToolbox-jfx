package cz.bliksoft.javautils.fx.controls.editors.multivalue;

import java.util.function.Function;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;

/**
 * A {@link ListEditor} that shows its items in columns of its own instead of one
 * inline-editable value. The list editing is the same: add (supplier or choices),
 * remove with {@link #setRemovable removability}, ordering with drag and drop,
 * copy/paste and {@link #getItems()}.
 * <p>
 * Items are not edited inline. A double-click, ENTER, Alt+Enter and the Edit
 * button run the {@link #setEditAction edit action}, which typically opens the
 * item in a form or dialog; after a change made there call
 * {@link #updateSelectedItem} (a new value) or {@link #refresh()} (the same object
 * changed).
 *
 * @param <V> the type of items
 */
public class TableListEditor<V> extends ListEditor<V> {

	public TableListEditor() {
		tableHeaderShown = true;
		table().getColumns().remove(valueColumn());
		table().setEditable(false);
		table().setPrefHeight(160);
		table().addEventHandler(MouseEvent.MOUSE_CLICKED, e -> {
			if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2
					&& table().getSelectionModel().getSelectedItem() != null)
				runEditAction();
		});
	}

	/** Adds a column showing a text of each item. */
	public void addColumn(String title, double prefWidth, Function<? super V, String> text) {
		addColumn(title, prefWidth, text, null);
	}

	/**
	 * Adds a column showing a text of each item.
	 *
	 * @param tooltip the tooltip of a cell, {@code null} or returning {@code null}
	 *                for none
	 */
	public void addColumn(String title, double prefWidth, Function<? super V, String> text,
			Function<? super V, String> tooltip) {
		TableColumn<ListEntry<V>, V> column = new TableColumn<>(title);
		column.setPrefWidth(prefWidth);
		column.setSortable(false);
		column.setReorderable(false);
		column.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().value.get()));
		column.setCellFactory(c -> new TableCell<>() {
			@Override
			protected void updateItem(V item, boolean empty) {
				super.updateItem(item, empty);
				setText(empty || item == null ? null : text.apply(item));
				String tip = empty || item == null || tooltip == null ? null : tooltip.apply(item);
				setTooltip(tip != null ? new Tooltip(tip) : null);
			}
		});
		table().getColumns().add(column);
	}

	/** Sets the text shown when there are no items. */
	public void setPlaceholderText(String text) {
		table().setPlaceholder(new javafx.scene.control.Label(text));
	}
}
