package cz.bliksoft.javautils.app.ui.builder;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import cz.bliksoft.javautils.xmlfilesystem.FileObject;

/**
 * A built UI - a fragment ({@link UIComposer#buildFragment}) or a window
 * ({@link UIComposer#buildUI}, the main one also at
 * {@code BSAppUI.getMainUI()}): its root and the parts that carry an
 * {@code id}. The definition describes the layout; code takes the parts and
 * finishes them - data, item suppliers, actions that need the owner's state.
 * <p>
 * In a fragment every id is unique. A window may repeat one (a fragment linked
 * into two places); such an id is ambiguous for {@link #get} and
 * {@link #require}, and {@link #getAll} returns each part.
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
	private final Map<String, List<Object>> parts;

	UIFragment(FileObject definition, Object root, Map<String, List<Object>> parts) {
		this.definition = definition;
		this.root = root;
		Map<String, List<Object>> copy = new LinkedHashMap<>();
		parts.forEach((id, same) -> copy.put(id, List.copyOf(same)));
		this.parts = Collections.unmodifiableMap(copy);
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

	/**
	 * The part with the given id, if there is one of the given type.
	 *
	 * @throws IllegalStateException when the id is ambiguous
	 */
	public <T> Optional<T> get(String id, Class<T> type) {
		Object part = single(id);
		return type.isInstance(part) ? Optional.of(type.cast(part)) : Optional.empty();
	}

	/**
	 * The part with the given id.
	 *
	 * @throws IllegalStateException when there is no such part, it is of another
	 *                               type or the id is ambiguous; the message names
	 *                               the definition
	 */
	public <T> T require(String id, Class<T> type) {
		Object part = single(id);
		if (part == null)
			throw new IllegalStateException(
					"The UI fragment " + definition.getFullPath() + " has no part with id '" + id + "'");
		if (!type.isInstance(part))
			throw new IllegalStateException("The part '" + id + "' of the UI fragment " + definition.getFullPath()
					+ " is " + describe(part) + ", not " + type.getSimpleName());
		return type.cast(part);
	}

	/**
	 * Every part with the given id that is of the given type, in build order; empty
	 * when there is none.
	 */
	public <T> List<T> getAll(String id, Class<T> type) {
		return parts.getOrDefault(id, List.of()).stream().filter(type::isInstance).map(type::cast).toList();
	}

	/** The ids of the parts, in build order. */
	public java.util.Set<String> ids() {
		return parts.keySet();
	}

	/** The fragment's definition. */
	public FileObject definition() {
		return definition;
	}

	/** The only part with the id, or {@code null}; refuses an ambiguous id. */
	private Object single(String id) {
		List<Object> same = parts.get(id);
		if (same == null || same.isEmpty())
			return null;
		if (same.size() > 1)
			throw new IllegalStateException("The id '" + id + "' is used " + same.size() + " times in the UI "
					+ definition.getFullPath() + "; use getAll");
		return same.get(0);
	}

	private static String describe(Object o) {
		return o == null ? "nothing" : "a " + o.getClass().getSimpleName();
	}
}
