package cz.bliksoft.javautils.app.ui.builder.loaders.pane;

import java.util.Arrays;

import cz.bliksoft.javautils.app.ui.builder.ChildrenAwareLoader;
import cz.bliksoft.javautils.app.ui.builder.FxAttrHelper;
import cz.bliksoft.javautils.xmlfilesystem.FileLoader;
import cz.bliksoft.javautils.xmlfilesystem.FileObject;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.control.SplitPane;

/**
 * {@link SplitPane} ({@code orientation}, {@code dividerPositions}, e.g.
 * {@code 0.3,0.7}). The divider positions are applied after the children are
 * added: a split pane without items has no dividers to set. With the common
 * attribute {@code stateKey}, saved positions replace them.
 */
public class SplitPaneFileLoader extends FileLoader implements ChildrenAwareLoader {
	@Override
	public Object loadObject(FileObject file) {
		SplitPane sp = new SplitPane();
		sp.setOrientation(FxAttrHelper.orientation(file, "orientation", Orientation.HORIZONTAL));
		return sp;
	}

	@Override
	public void afterChildren(Node node, FileObject file) {
		SplitPane sp = (SplitPane) node;

		String div = file.getAttribute("dividerPositions", null);
		if (div == null || div.isBlank())
			return;
		String[] parts = div.split(",");
		double[] vals = new double[parts.length];
		int n = 0;
		for (String p : parts) {
			try {
				vals[n] = Double.parseDouble(p.trim());
				n++;
			} catch (NumberFormatException ignored) {
			}
		}
		if (n > 0)
			sp.setDividerPositions(Arrays.copyOf(vals, n));
	}

	@Override
	public String getSupportedType() {
		return "SplitPane";
	}
}
