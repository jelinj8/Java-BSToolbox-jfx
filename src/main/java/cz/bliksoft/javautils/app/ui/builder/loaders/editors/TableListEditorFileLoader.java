package cz.bliksoft.javautils.app.ui.builder.loaders.editors;

import cz.bliksoft.javautils.fx.controls.editors.multivalue.TableListEditor;
import cz.bliksoft.javautils.xmlfilesystem.FileLoader;
import cz.bliksoft.javautils.xmlfilesystem.FileObject;

/**
 * {@code type="TableListEditor"}: a {@link TableListEditor}. Attributes:
 * {@code title} (localized), {@code ordering}, {@code insertAfterSelection},
 * {@code placeholder} (localized). Columns, items and actions are set in code.
 */
public class TableListEditorFileLoader extends FileLoader {
	@Override
	public Object loadObject(FileObject file) {
		TableListEditor<Object> editor = new TableListEditor<>();
		EditorAttributes.apply(editor, file);
		String placeholder = file.getLocalizedAttribute("placeholder", null);
		if (placeholder != null)
			editor.setPlaceholderText(placeholder);
		return editor;
	}

	@Override
	public String getSupportedType() {
		return "TableListEditor";
	}
}
