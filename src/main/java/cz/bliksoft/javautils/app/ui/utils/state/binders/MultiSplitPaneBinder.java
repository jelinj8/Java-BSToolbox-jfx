package cz.bliksoft.javautils.app.ui.utils.state.binders;

import cz.bliksoft.javautils.app.BSAppJFX;
import cz.bliksoft.javautils.app.ui.utils.state.FxStateBinder;
import cz.bliksoft.javautils.fx.controls.split.MultiSplitPane;
import cz.bliksoft.javautils.fx.controls.split.SplitSlot;
import javafx.scene.Node;

/**
 * Saves the slot values of a {@link MultiSplitPane} ({@code <prefix>.slots},
 * for example {@code px:220,rest,px:300}) and its collapsed slots
 * ({@code <prefix>.collapsed}). The pane computes the lengths from them in each
 * layout, so restoring needs no size of the window. A saved state that does not
 * fit the slots (another count or other modes) is ignored.
 */
public final class MultiSplitPaneBinder implements FxStateBinder {

	@Override
	public boolean supports(Node n) {
		return n instanceof MultiSplitPane;
	}

	@Override
	public void save(Node n, String pfx) {
		MultiSplitPane sp = (MultiSplitPane) n;
		BSAppJFX.getLocalProperties().put(pfx + ".slots", SplitSlot.encodeValues(sp.getSlots()));
		BSAppJFX.getLocalProperties().put(pfx + ".collapsed", SplitSlot.encodeCollapsed(sp.getSlots()));
	}

	@Override
	public void restore(Node n, String pfx) {
		MultiSplitPane sp = (MultiSplitPane) n;
		if (SplitSlot.decodeValues(BSAppJFX.getLocalProperties().getProperty(pfx + ".slots"), sp.getSlots()))
			SplitSlot.decodeCollapsed(BSAppJFX.getLocalProperties().getProperty(pfx + ".collapsed"), sp.getSlots());
	}
}
