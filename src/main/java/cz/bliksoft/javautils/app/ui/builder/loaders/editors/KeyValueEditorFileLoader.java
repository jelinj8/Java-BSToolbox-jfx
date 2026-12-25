package cz.bliksoft.javautils.app.ui.builder.loaders.editors;

import cz.bliksoft.javautils.fx.controls.editors.multivalue.KeyValueEditor;
import cz.bliksoft.javautils.xmlfilesystem.FileLoader;
import cz.bliksoft.javautils.xmlfilesystem.FileObject;

/**
 * {@code type="KeyValueEditor"}: a {@link KeyValueEditor}. Attributes:
 * {@code typedValues} (the typed value mode, fixed at construction),
 * {@code title} and {@code placeholder} (localized), {@code ordering},
 * {@code keysEditable}, {@code inlineEditing},
 * {@code keysRestrictedToRegistry}, {@code dialogButton}. The registry,
 * providers, values and actions are set in code.
 */
public class KeyValueEditorFileLoader extends FileLoader {
	@Override
	public Object loadObject(FileObject file) {
		KeyValueEditor<Object> editor = new KeyValueEditor<>(Boolean.TRUE.equals(file.getBool("typedValues")));
		EditorAttributes.apply(editor, file);
		String placeholder = file.getLocalizedAttribute("placeholder", null);
		if (placeholder != null)
			editor.setPlaceholderText(placeholder);
		Boolean b = file.getBool("keysEditable");
		if (b != null)
			editor.setKeysEditable(b);
		b = file.getBool("inlineEditing");
		if (b != null)
			editor.setInlineEditing(b);
		b = file.getBool("keysRestrictedToRegistry");
		if (b != null)
			editor.setKeysRestrictedToRegistry(b);
		b = file.getBool("dialogButton");
		if (b != null)
			editor.setToolbarDialogButtonEnabled(b);
		return editor;
	}

	@Override
	public String getSupportedType() {
		return "KeyValueEditor";
	}
}
