package cz.bliksoft.javautils.app.ui.builder.loaders.editors;

import cz.bliksoft.javautils.fx.controls.editors.multivalue.KeyValueEditor;
import cz.bliksoft.javautils.fx.controls.editors.multivalue.ListEditor;
import cz.bliksoft.javautils.xmlfilesystem.FileObject;

/**
 * The attributes the multivalue editor loaders share. The loaders build the
 * editor only; items, columns and actions are set by the code that owns it, see
 * {@code UIComposer.buildFragment}.
 */
final class EditorAttributes {

	private EditorAttributes() {
	}

	/**
	 * {@code title} (localized), {@code ordering}, {@code insertAfterSelection}.
	 */
	static void apply(ListEditor<?> editor, FileObject file) {
		String title = file.getLocalizedAttribute("title", null);
		if (title != null)
			editor.setTitle(title);
		Boolean ordering = file.getBool("ordering");
		if (ordering != null)
			editor.setOrderingEnabled(ordering);
		Boolean insertAfterSelection = file.getBool("insertAfterSelection");
		if (insertAfterSelection != null)
			editor.setInsertAfterSelection(insertAfterSelection);
	}

	/** {@code title} (localized), {@code ordering}. */
	static void apply(KeyValueEditor<?> editor, FileObject file) {
		String title = file.getLocalizedAttribute("title", null);
		if (title != null)
			editor.setTitle(title);
		Boolean ordering = file.getBool("ordering");
		if (ordering != null)
			editor.setOrderingEnabled(ordering);
	}
}
