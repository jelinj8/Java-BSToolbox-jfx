package cz.bliksoft.javautils.app.ui.context;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javafx.beans.binding.Bindings;
import javafx.scene.Node;
import javafx.scene.control.MenuItem;

/**
 * Binds components to the current context
 * ({@link cz.bliksoft.javautils.context.Context#getCurrentContext()}), the way
 * {@code ActionBinder} binds them to actions: a toolbar, menu or any node can
 * be shown or enabled only while a value of some type is in the context - e.g.
 * a debug toolbar only while a graph editor is active.
 *
 * <p>
 * In UI definitions the same is available as the attributes
 * {@code contextVisible} and {@code contextEnabled} (see {@code UIComposer}),
 * whose value is a class name or another context key.
 *
 * <p>
 * Visibility is combined with the component's other visibility conditions (its
 * action, automatic hiding) through {@link VisibilityConditions}.
 */
public final class ContextBinder {

	private ContextBinder() {
	}

	/**
	 * Watches the current context for a key.
	 *
	 * @param key a {@link Class} (a value assignable to it matches) or any other
	 *            context key (matched by equality)
	 */
	public static ContextBinding watch(Object key) {
		return new ContextBinding(key);
	}

	/**
	 * Resolves a key written in a UI definition: a class name if such a class
	 * exists (through the thread context class loader, then this class's loader),
	 * otherwise the text itself.
	 */
	public static Object resolveKey(String key) {
		String k = key.trim();
		ClassLoader tccl = Thread.currentThread().getContextClassLoader();
		for (ClassLoader cl : new ClassLoader[] { tccl, ContextBinder.class.getClassLoader() }) {
			if (cl == null)
				continue;
			try {
				return Class.forName(k, false, cl);
			} catch (ClassNotFoundException | LinkageError ignored) {
			}
		}
		return k;
	}

	/** The node is visible and managed only while the key is in the context. */
	public static ContextBinding bindVisible(Node node, Object key) {
		ContextBinding b = watch(key);
		VisibilityConditions.add(node, b.present());
		keep(node.getProperties(), b);
		return b;
	}

	/** The menu item is visible only while the key is in the context. */
	public static ContextBinding bindVisible(MenuItem item, Object key) {
		ContextBinding b = watch(key);
		VisibilityConditions.add(item, b.present());
		keep(item.getProperties(), b);
		return b;
	}

	/**
	 * The node is enabled only while the key is in the context. Replaces any other
	 * binding of its {@code disable} property.
	 */
	public static ContextBinding bindEnabled(Node node, Object key) {
		ContextBinding b = watch(key);
		node.disableProperty().bind(Bindings.not(b.present()));
		keep(node.getProperties(), b);
		return b;
	}

	/**
	 * The menu item is enabled only while the key is in the context. Replaces any
	 * other binding of its {@code disable} property.
	 */
	public static ContextBinding bindEnabled(MenuItem item, Object key) {
		ContextBinding b = watch(key);
		item.disableProperty().bind(Bindings.not(b.present()));
		keep(item.getProperties(), b);
		return b;
	}

	/**
	 * Keeps the binding as long as the component: the context refers to it only
	 * weakly, and the component itself holds just its {@code present} property.
	 */
	@SuppressWarnings("unchecked")
	static void keep(Map<Object, Object> properties, ContextBinding b) {
		((List<ContextBinding>) properties.computeIfAbsent(ContextBinder.class.getName(), k -> new ArrayList<>()))
				.add(b);
	}
}
