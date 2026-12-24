package cz.bliksoft.javautils.app.ui.builder.loaders.controls;

import cz.bliksoft.javautils.app.ui.builder.FxAttrHelper;
import cz.bliksoft.javautils.xmlfilesystem.FileLoader;
import cz.bliksoft.javautils.xmlfilesystem.FileObject;
import javafx.geometry.Orientation;
import javafx.scene.control.Separator;

/**
 * {@code Separator}: a line between groups of controls, e.g. in a toolbar
 * (there it takes the orientation the toolbar gives it). Attribute
 * {@code orientation}: {@code HORIZONTAL} or {@code VERTICAL}.
 */
public class SeparatorFileLoader extends FileLoader {
	@Override
	public Object loadObject(FileObject file) {
		Separator s = new Separator();
		Orientation o = FxAttrHelper.orientation(file, "orientation", null);
		if (o != null)
			s.setOrientation(o);
		return s;
	}

	@Override
	public String getSupportedType() {
		return "Separator";
	}
}
