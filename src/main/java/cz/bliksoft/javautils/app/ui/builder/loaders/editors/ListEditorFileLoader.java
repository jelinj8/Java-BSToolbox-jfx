package cz.bliksoft.javautils.app.ui.builder.loaders.editors;

import cz.bliksoft.javautils.fx.controls.editors.multivalue.ListEditor;
import cz.bliksoft.javautils.xmlfilesystem.FileLoader;
import cz.bliksoft.javautils.xmlfilesystem.FileObject;

/**
 * {@code type="ListEditor"}: a {@link ListEditor}. Attributes: {@code title}
 * (localized), {@code ordering}, {@code insertAfterSelection}. Items, value
 * editors and actions are set in code.
 */
public class ListEditorFileLoader extends FileLoader {
	@Override
	public Object loadObject(FileObject file) {
		ListEditor<Object> editor = new ListEditor<>();
		EditorAttributes.apply(editor, file);
		return editor;
	}

	@Override
	public String getSupportedType() {
		return "ListEditor";
	}
}
