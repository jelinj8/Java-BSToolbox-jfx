package cz.bliksoft.javautils.app.ui.context;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javafx.beans.Observable;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.value.ObservableBooleanValue;
import javafx.scene.Node;
import javafx.scene.control.MenuItem;

/**
 * Combines several conditions into the visibility of one component: the
 * component is visible only while all of them are {@code true}. A {@link Node}
 * is also managed only while visible, so a hidden node leaves no gap in the
 * layout.
 *
 * <p>
 * Everything that drives visibility goes through here (the action of a control
 * in {@code ActionBinder}, a context condition from {@link ContextBinder}, the
 * automatic hiding of menus and toolbars in {@code UIComposer}), so the
 * conditions add up instead of replacing each other. Binding
 * {@code visibleProperty()} directly afterwards still replaces them all.
 *
 * <p>
 * The conditions are kept in the component's {@code getProperties()} map, so
 * they live as long as the component.
 */
public final class VisibilityConditions {

	private static final String KEY = VisibilityConditions.class.getName();

	private VisibilityConditions() {
	}

	/** Adds a condition to the visibility (and managed state) of the node. */
	public static void add(Node node, ObservableBooleanValue condition) {
		List<ObservableBooleanValue> conditions = conditions(node.getProperties());
		conditions.add(condition);
		BooleanBinding all = all(conditions);
		node.visibleProperty().bind(all);
		node.managedProperty().bind(all);
	}

	/** Adds a condition to the visibility of the menu item. */
	public static void add(MenuItem item, ObservableBooleanValue condition) {
		List<ObservableBooleanValue> conditions = conditions(item.getProperties());
		conditions.add(condition);
		item.visibleProperty().bind(all(conditions));
	}

	/** @return the conditions added to the node so far, a copy */
	public static List<ObservableBooleanValue> of(Node node) {
		return List.copyOf(conditions(node.getProperties()));
	}

	/** @return the conditions added to the menu item so far, a copy */
	public static List<ObservableBooleanValue> of(MenuItem item) {
		return List.copyOf(conditions(item.getProperties()));
	}

	@SuppressWarnings("unchecked")
	private static List<ObservableBooleanValue> conditions(Map<Object, Object> properties) {
		return (List<ObservableBooleanValue>) properties.computeIfAbsent(KEY, k -> new ArrayList<>());
	}

	private static BooleanBinding all(List<ObservableBooleanValue> conditions) {
		List<ObservableBooleanValue> copy = List.copyOf(conditions);
		return Bindings.createBooleanBinding(() -> copy.stream().allMatch(ObservableBooleanValue::get),
				copy.toArray(Observable[]::new));
	}
}
