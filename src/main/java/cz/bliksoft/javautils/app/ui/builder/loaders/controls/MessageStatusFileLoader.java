package cz.bliksoft.javautils.app.ui.builder.loaders.controls;

import cz.bliksoft.javautils.app.ui.components.MessageStatusProvider;
import cz.bliksoft.javautils.xmlfilesystem.FileLoader;
import cz.bliksoft.javautils.xmlfilesystem.FileObject;

/**
 * {@code type="MessageStatus"}: the status bar label of
 * {@link cz.bliksoft.javautils.app.ui.BSAppUI#showStatusMessage(String)} (a
 * {@link MessageStatusProvider}, shown for a while after each message).
 */
public class MessageStatusFileLoader extends FileLoader {

	@Override
	public Object loadObject(FileObject f) {
		return new MessageStatusProvider();
	}

	@Override
	public String getSupportedType() {
		return "MessageStatus";
	}
}
