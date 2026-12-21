package cz.bliksoft.javautils.app.ui.builder.loaders.pane;

import cz.bliksoft.javautils.app.ui.builder.FxAttrHelper;
import cz.bliksoft.javautils.fx.controls.split.MultiSplitPane;
import cz.bliksoft.javautils.xmlfilesystem.FileLoader;
import cz.bliksoft.javautils.xmlfilesystem.FileObject;
import javafx.geometry.Orientation;

/**
 * {@link MultiSplitPane} ({@code orientation}). Its children are added by the
 * UI composer with their slots: attribute {@code slot} = {@code px:220},
 * {@code pct:30} or {@code rest} (default), optional {@code slot.min},
 * {@code slot.max} and {@code slot.collapsible}. With the common attribute
 * {@code stateKey} the slot sizes and collapsed slots are saved and restored.
 */
public class MultiSplitPaneFileLoader extends FileLoader {
	@Override
	public Object loadObject(FileObject file) {
		return new MultiSplitPane(FxAttrHelper.orientation(file, "orientation", Orientation.HORIZONTAL));
	}

	@Override
	public String getSupportedType() {
		return "MultiSplitPane";
	}
}
