package cz.bliksoft.javautils.app.ui.builder;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;

import cz.bliksoft.javautils.xmlfilesystem.FileObject;

/**
 * A UI fragment built by {@link UIComposer#buildFragment}: its root and the
 * parts that carry an {@code id}. The definition describes the layout; the code
 * that builds the fragment takes the parts and finishes them - data, item
 * suppliers, actions that need the owner's state.
 *
 * <pre>
 * UIFragment f = UIComposer.buildFragment("core/ui/fragments/graph/resources");
 * TableListEditor&lt;GraphResource&gt; list = f.require("resources", TableListEditor.class);
 * list.addColumn(...);
 * </pre>
 */
public final class UIFragment {

	private final FileObject definition;
	private final Object root;
	private final Map<String, Object> parts;

	UIFragment(FileObject definition, Object root, Map<String, Object> parts) {
		this.definition = definition;
		this.root = root;
		this.parts = parts == null ? Map.of() : Collections.unmodifiableMap(parts);
	}

	/**
	 * The fragment's root: a {@code Node}, or a {@code MenuItem}, {@code Menu} or
	 * {@code ContextMenu} for a menu fragment.
	 */
	public Object root() {
		return root;
	}

	/**
	 * The root as the given type.
	 *
	 * @throws IllegalStateException when the root is not of that type
	 */
	public <T> T root(Class<T> type) {
		if (!type.isInstance(root))
			throw new IllegalStateException("The root of the UI fragment " + definition.getFullPath() + " is "
					+ describe(root) + ", not " + type.getSimpleName());
		return type.cast(root);
	}

	/** The part with the given id, if there is one of the given type. */
	public <T> Optional<T> get(String id, Class<T> type) {
		Object part = parts.get(id);
		return type.isInstance(part) ? Optional.of(type.cast(part)) : Optional.empty();
	}

	/**
	 * The part with the given id.
	 *
	 * @throws IllegalStateException when there is no such part, or it is of another
	 *                               type; the message names the definition
	 */
	public <T> T require(String id, Class<T> type) {
		Object part = parts.get(id);
		if (part == null)
			throw new IllegalStateException(
					"The UI fragment " + definition.getFullPath() + " has no part with id '" + id + "'");
		if (!type.isInstance(part))
			throw new IllegalStateException("The part '" + id + "' of the UI fragment " + definition.getFullPath()
					+ " is " + describe(part) + ", not " + type.getSimpleName());
		return type.cast(part);
	}

	/** The ids of the fragment's parts, in build order. */
	public java.util.Set<String> ids() {
		return parts.keySet();
	}

	/** The fragment's definition. */
	public FileObject definition() {
		return definition;
	}

	private static String describe(Object o) {
		return o == null ? "nothing" : "a " + o.getClass().getSimpleName();
	}
}
