package cz.bliksoft.javautils.fx.controls.split;

import java.util.ArrayList;
import java.util.List;

import cz.bliksoft.javautils.fx.controls.split.SplitSlot.Mode;

/**
 * Lengths of the slots of a {@link MultiSplitPane}, without any scene: the
 * pane only lays out what this class computes.
 * <ol>
 * <li>Collapsed slots get 0.</li>
 * <li>Pixel slots get their value.</li>
 * <li>Percent slots share the remainder by their values (with a rest slot, a
 * value is a percentage of the remainder; without one, the values are
 * relative).</li>
 * <li>Rest slots share what is left.</li>
 * <li>When the length is too small, percent and rest slots shrink to their
 * minimums first, then the pixel slots, in proportion to what they can give;
 * below the sum of the minimums the content overflows.</li>
 * </ol>
 * Every length lies between the slot's minimum and maximum.
 */
public final class SplitLayout {

	private SplitLayout() {
	}

	/**
	 * @param slots     the slots
	 * @param mins      the minimum length of each slot (already resolved)
	 * @param available the length for the slots, dividers excluded
	 * @return the length of each slot
	 */
	public static double[] sizes(List<SplitSlot> slots, double[] mins, double available) {
		int n = slots.size();
		double[] s = new double[n];
		double[] min = new double[n];
		double[] max = new double[n];
		for (int i = 0; i < n; i++) {
			SplitSlot slot = slots.get(i);
			max[i] = Math.max(0, slot.getMax());
			min[i] = Math.min(Math.max(0, mins[i]), max[i]);
		}

		List<Integer> pixels = new ArrayList<>();
		List<Integer> percents = new ArrayList<>();
		List<Integer> rests = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			SplitSlot slot = slots.get(i);
			if (slot.isCollapsed())
				continue;
			switch (slot.getMode()) {
			case PIXELS -> pixels.add(i);
			case PERCENT -> percents.add(i);
			case REST -> rests.add(i);
			}
		}

		double pixelSum = 0;
		for (int i : pixels) {
			s[i] = clamp(slots.get(i).getValue(), min[i], max[i]);
			pixelSum += s[i];
		}
		double remainder = Math.max(0, available - pixelSum);

		double pctSum = 0;
		for (int i : percents)
			pctSum += Math.max(0, slots.get(i).getValue());
		double used = pixelSum;
		for (int i : percents) {
			double v = Math.max(0, slots.get(i).getValue());
			double share = !rests.isEmpty() ? v / 100 : pctSum > 0 ? v / pctSum : 1.0 / percents.size();
			s[i] = clamp(remainder * share, min[i], max[i]);
			used += s[i];
		}
		if (!rests.isEmpty()) {
			double each = Math.max(0, available - used) / rests.size();
			for (int i : rests)
				s[i] = clamp(each, min[i], max[i]);
		}

		double diff = available - sum(s);
		if (diff < 0) {
			List<Integer> flexible = new ArrayList<>(percents);
			flexible.addAll(rests);
			double over = shrink(s, min, flexible, -diff);
			shrink(s, min, pixels, over);
		} else if (diff > 0) {
			List<Integer> target = !rests.isEmpty() ? rests : percents;
			double left = grow(s, max, target, diff);
			if (left > 0) {
				// nothing flexible can take it: the last visible slot does
				for (int i = n - 1; i >= 0; i--)
					if (!slots.get(i).isCollapsed()) {
						s[i] += left;
						break;
					}
			}
		}
		return s;
	}

	/**
	 * Applies a drag of the divider after slot {@code divider} by {@code delta}
	 * to the values of the slots on both sides: a pixel slot gets its new length,
	 * a percent slot its new share; a rest slot follows by itself.
	 *
	 * @param sizes the current lengths (from {@link #sizes})
	 * @return whether a value changed
	 */
	public static boolean drag(List<SplitSlot> slots, double[] mins, double available, double[] sizes, int divider,
			double delta) {
		int a = divider;
		int b = divider + 1;
		if (b >= slots.size())
			return false;
		SplitSlot sa = slots.get(a);
		SplitSlot sb = slots.get(b);
		if (sa.isCollapsed() || sb.isCollapsed())
			return false;
		if (sa.getMode() == Mode.REST && sb.getMode() == Mode.REST)
			return false;

		double minA = Math.min(Math.max(0, mins[a]), sa.getMax());
		double minB = Math.min(Math.max(0, mins[b]), sb.getMax());
		double lo = Math.max(minA - sizes[a], sizes[b] - sb.getMax());
		double hi = Math.min(sa.getMax() - sizes[a], sizes[b] - minB);
		double d = lo > hi ? 0 : clamp(delta, lo, hi);
		if (d == 0)
			return false;

		double[] s = sizes.clone();
		s[a] += d;
		s[b] -= d;

		boolean hasRest = false;
		double pixelSum = 0;
		for (int i = 0; i < slots.size(); i++) {
			SplitSlot slot = slots.get(i);
			if (slot.isCollapsed())
				continue;
			if (slot.getMode() == Mode.REST)
				hasRest = true;
			else if (slot.getMode() == Mode.PIXELS)
				pixelSum += s[i];
		}
		double remainder = Math.max(0, available - pixelSum);

		for (int i : new int[] { a, b })
			if (slots.get(i).getMode() == Mode.PIXELS)
				slots.get(i).setValue(s[i]);
		if (remainder > 0) {
			for (int i = 0; i < slots.size(); i++) {
				SplitSlot slot = slots.get(i);
				if (slot.getMode() != Mode.PERCENT || slot.isCollapsed())
					continue;
				// with a rest slot only the dragged ones change; without one all
				// percent values are recomputed so that they sum to 100
				if (!hasRest || i == a || i == b)
					slot.setValue(s[i] / remainder * 100);
			}
		}
		return true;
	}

	private static double shrink(double[] s, double[] min, List<Integer> idx, double over) {
		double capacity = 0;
		for (int i : idx)
			capacity += Math.max(0, s[i] - min[i]);
		if (capacity <= 0 || over <= 0)
			return over;
		double take = Math.min(over, capacity);
		for (int i : idx)
			s[i] -= take * Math.max(0, s[i] - min[i]) / capacity;
		return over - take;
	}

	private static double grow(double[] s, double[] max, List<Integer> idx, double extra) {
		List<Integer> open = new ArrayList<>();
		for (int i : idx)
			if (max[i] - s[i] > 0)
				open.add(i);
		while (extra > 1e-9 && !open.isEmpty()) {
			double each = extra / open.size();
			List<Integer> still = new ArrayList<>();
			for (int i : open) {
				double add = Math.min(each, max[i] - s[i]);
				s[i] += add;
				extra -= add;
				if (max[i] - s[i] > 0)
					still.add(i);
			}
			if (still.size() == open.size())
				break;
			open = still;
		}
		return Math.max(0, extra);
	}

	private static double sum(double[] s) {
		double t = 0;
		for (double v : s)
			t += v;
		return t;
	}

	private static double clamp(double v, double min, double max) {
		return Math.max(min, Math.min(max, v));
	}
}
