package cz.bliksoft.javautils.fx.controls.split;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class SplitLayoutTest {

	private static final double E = 1e-6;

	private static double[] mins(double... m) {
		return m;
	}

	@Test
	void pixelSlotsKeepTheirSizeAndTheRestTakesTheChange() {
		List<SplitSlot> s = List.of(SplitSlot.pixels(200), SplitSlot.rest(), SplitSlot.pixels(300));
		assertArrayEquals(new double[] { 200, 700, 300 }, SplitLayout.sizes(s, mins(150, 0, 180), 1200), E);
		assertArrayEquals(new double[] { 200, 1300, 300 }, SplitLayout.sizes(s, mins(150, 0, 180), 1800), E);
	}

	@Test
	void percentSlotsShareTheRemainder() {
		List<SplitSlot> withRest = List.of(SplitSlot.pixels(100), SplitSlot.percent(25), SplitSlot.rest());
		assertArrayEquals(new double[] { 100, 225, 675 }, SplitLayout.sizes(withRest, mins(0, 0, 0), 1000), E);

		// without a rest slot the values are relative and fill everything
		List<SplitSlot> relative = List.of(SplitSlot.pixels(100), SplitSlot.percent(30), SplitSlot.percent(10));
		assertArrayEquals(new double[] { 100, 675, 225 }, SplitLayout.sizes(relative, mins(0, 0, 0), 1000), E);
	}

	@Test
	void severalRestSlotsShareEqually() {
		List<SplitSlot> s = List.of(SplitSlot.rest(), SplitSlot.pixels(200), SplitSlot.rest());
		assertArrayEquals(new double[] { 400, 200, 400 }, SplitLayout.sizes(s, mins(0, 0, 0), 1000), E);
	}

	@Test
	void tooLittleSpaceShrinksTheFlexibleSlotsFirst() {
		List<SplitSlot> s = List.of(SplitSlot.pixels(200), SplitSlot.rest(), SplitSlot.pixels(300));
		// the rest slot goes down to its minimum of 100 first
		assertArrayEquals(new double[] { 200, 100, 300 }, SplitLayout.sizes(s, mins(150, 100, 180), 600), E);
		// then the pixel slots, in proportion to what they can give (50 and 120)
		double[] r = SplitLayout.sizes(s, mins(150, 100, 180), 513);
		assertEquals(100, r[1], E);
		assertEquals(200 - 50 * 87 / 170.0, r[0], E);
		assertEquals(300 - 120 * 87 / 170.0, r[2], E);
		// below all minimums the slots keep their minimums (the content overflows)
		assertArrayEquals(new double[] { 150, 100, 180 }, SplitLayout.sizes(s, mins(150, 100, 180), 300), E);
	}

	@Test
	void minimumAndMaximumBoundTheValues() {
		List<SplitSlot> s = List.of(SplitSlot.pixels(50).min(120), SplitSlot.rest().max(400), SplitSlot.pixels(900).max(300));
		// rest is capped at 400, so the last visible slot takes what is left
		assertArrayEquals(new double[] { 120, 400, 480 }, SplitLayout.sizes(s, mins(120, 0, 0), 1000), E);
	}

	@Test
	void collapsedSlotsGetNothing() {
		SplitSlot left = SplitSlot.pixels(200).collapsible(true);
		List<SplitSlot> s = List.of(left, SplitSlot.rest(), SplitSlot.pixels(300));
		left.setCollapsed(true);
		assertArrayEquals(new double[] { 0, 700, 300 }, SplitLayout.sizes(s, mins(150, 0, 180), 1000), E);
		left.setCollapsed(false);
		assertEquals(200, SplitLayout.sizes(s, mins(150, 0, 180), 1000)[0], E);

		SplitSlot fixed = SplitSlot.pixels(100);
		fixed.setCollapsed(true);
		assertFalse(fixed.isCollapsed(), "only collapsible slots collapse");
	}

	@Test
	void draggingSetsPixelsAndShares() {
		SplitSlot left = SplitSlot.pixels(200);
		SplitSlot right = SplitSlot.pixels(300);
		List<SplitSlot> s = List.of(left, SplitSlot.rest(), right);
		double[] m = mins(150, 0, 180);
		double[] sizes = SplitLayout.sizes(s, m, 1200);
		assertTrue(SplitLayout.drag(s, m, 1200, sizes, 0, 40));
		assertEquals(240, left.getValue(), E);
		assertTrue(SplitLayout.drag(s, m, 1200, SplitLayout.sizes(s, m, 1200), 1, 50));
		assertEquals(250, right.getValue(), E);
		// the minimum stops the drag
		SplitLayout.drag(s, m, 1200, SplitLayout.sizes(s, m, 1200), 0, -500);
		assertEquals(150, left.getValue(), E);

		// percent next to rest: only that share changes
		SplitSlot pct = SplitSlot.percent(25);
		List<SplitSlot> p = List.of(SplitSlot.pixels(100), pct, SplitSlot.rest());
		double[] pm = mins(0, 0, 0);
		SplitLayout.drag(p, pm, 1000, SplitLayout.sizes(p, pm, 1000), 1, 90);
		assertEquals(35, pct.getValue(), E); // (225 + 90) / 900

		// two relative percent slots: the values are recomputed to sum to 100
		SplitSlot a = SplitSlot.percent(1);
		SplitSlot b = SplitSlot.percent(1);
		List<SplitSlot> r = List.of(a, b);
		SplitLayout.drag(r, mins(0, 0), 1000, SplitLayout.sizes(r, mins(0, 0), 1000), 0, 100);
		assertEquals(60, a.getValue(), E);
		assertEquals(40, b.getValue(), E);

		// two rest slots cannot be dragged
		List<SplitSlot> rests = List.of(SplitSlot.rest(), SplitSlot.rest());
		assertFalse(SplitLayout.drag(rests, mins(0, 0), 1000, SplitLayout.sizes(rests, mins(0, 0), 1000), 0, 100));
	}

	@Test
	void slotsAreParsedFromText() {
		assertEquals(SplitSlot.Mode.PIXELS, SplitSlot.parse("px:220").getMode());
		assertEquals(220, SplitSlot.parse(" px: 220 ").getValue(), E);
		assertEquals(30, SplitSlot.parse("pct:30").getValue(), E);
		assertEquals(SplitSlot.Mode.PERCENT, SplitSlot.parse("pct:30").getMode());
		assertEquals(SplitSlot.Mode.REST, SplitSlot.parse("rest").getMode());
		assertEquals(SplitSlot.Mode.REST, SplitSlot.parse(null).getMode());
		org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> SplitSlot.parse("220"));
		org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> SplitSlot.parse("px:x"));
	}

	@Test
	void stateRoundTripAndMismatch() {
		SplitSlot left = SplitSlot.pixels(200).collapsible(true);
		SplitSlot mid = SplitSlot.percent(30);
		List<SplitSlot> s = List.of(left, mid, SplitSlot.rest());
		left.setValue(222.5);
		left.setCollapsed(true);
		String values = SplitSlot.encodeValues(s);
		String collapsed = SplitSlot.encodeCollapsed(s);
		assertEquals("px:222.5,pct:30.0,rest", values);
		assertEquals("0", collapsed);

		SplitSlot left2 = SplitSlot.pixels(200).collapsible(true);
		SplitSlot mid2 = SplitSlot.percent(50);
		List<SplitSlot> s2 = List.of(left2, mid2, SplitSlot.rest());
		assertTrue(SplitSlot.decodeValues(values, s2));
		SplitSlot.decodeCollapsed(collapsed, s2);
		assertEquals(222.5, left2.getValue(), E);
		assertEquals(30, mid2.getValue(), E);
		assertTrue(left2.isCollapsed());

		// another layout keeps the defaults
		SplitSlot other = SplitSlot.pixels(100);
		List<SplitSlot> s3 = List.of(other, SplitSlot.rest());
		assertFalse(SplitSlot.decodeValues(values, s3));
		assertFalse(SplitSlot.decodeValues("pct:20,rest", s3));
		assertFalse(SplitSlot.decodeValues("0.12,0.83", s3));
		assertEquals(100, other.getValue(), E);
	}
}
