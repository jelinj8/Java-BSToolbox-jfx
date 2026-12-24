package cz.bliksoft.javautils.fx.controls.split;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import javafx.geometry.Orientation;
import javafx.scene.layout.Region;

class MultiSplitPaneSizeTest {

	private static Region item(double min, double pref) {
		Region r = new Region();
		r.setMinSize(min, min);
		r.setPrefSize(pref, pref);
		return r;
	}

	/**
	 * Across the orientation the pane needs only the largest minimum: a tall
	 * sidebar (e.g. a palette with every section expanded) must not make the whole
	 * pane taller than its window.
	 */
	@Test
	void theMinimumAcrossIsTheLargestChildMinimum() {
		MultiSplitPane horizontal = new MultiSplitPane(Orientation.HORIZONTAL);
		horizontal.add(item(50, 3000), SplitSlot.pixels(200)).add(item(80, 100), SplitSlot.rest());
		assertEquals(80, horizontal.minHeight(-1), 1e-6);
		assertEquals(3000, horizontal.prefHeight(-1), 1e-6);

		MultiSplitPane vertical = new MultiSplitPane(Orientation.VERTICAL);
		vertical.add(item(50, 3000), SplitSlot.pixels(200)).add(item(80, 100), SplitSlot.rest());
		assertEquals(80, vertical.minWidth(-1), 1e-6);
		assertEquals(3000, vertical.prefWidth(-1), 1e-6);
	}
}
