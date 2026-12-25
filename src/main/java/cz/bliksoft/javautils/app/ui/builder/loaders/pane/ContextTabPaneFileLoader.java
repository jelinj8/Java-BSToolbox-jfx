package cz.bliksoft.javautils.app.ui.builder.loaders.pane;

import cz.bliksoft.javautils.app.ui.builder.FxAttrHelper;
import cz.bliksoft.javautils.fx.controls.tabs.ContextTabPane;
import cz.bliksoft.javautils.fx.controls.tabs.ContextTabPane.TabClosing;
import cz.bliksoft.javautils.xmlfilesystem.FileLoader;
import cz.bliksoft.javautils.xmlfilesystem.FileObject;
import javafx.scene.control.TabPane.TabDragPolicy;

/**
 * {@code type="ContextTabPane"}: a {@link ContextTabPane}. Attributes:
 * {@code closing} ({@code disabled}, {@code enabled} - the default -,
 * {@code forced}), {@code side} ({@code TOP}, {@code BOTTOM}, {@code LEFT},
 * {@code RIGHT}), {@code tabDragPolicy} ({@code FIXED}, {@code REORDER}). Each
 * child entry becomes a tab, titled by its localized {@code text}, else by its
 * content's {@code ITitleProvider}, else by the entry's name.
 */
public class ContextTabPaneFileLoader extends FileLoader {
	@Override
	public Object loadObject(FileObject file) {
		ContextTabPane pane = new ContextTabPane();
		String closing = file.getAttribute("closing", null);
		if (closing != null && !closing.isBlank())
			pane.setClosing(TabClosing.valueOf(closing.trim().toUpperCase()));
		pane.setSide(FxAttrHelper.side(file, "side", pane.getSide()));
		String drag = file.getAttribute("tabDragPolicy", null);
		if (drag != null && !drag.isBlank())
			pane.setTabDragPolicy(TabDragPolicy.valueOf(drag.trim().toUpperCase()));
		return pane;
	}

	@Override
	public String getSupportedType() {
		return "ContextTabPane";
	}
}
