package cz.bliksoft.javautils.fx.controls.editors.multivalue;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * The key proposals of a {@link KeyValueEditor}'s key cell: the registry's
 * keys sorted by name (ignoring case), without those another row already uses,
 * and - while a key is typed - only those containing the typed text (ignoring
 * case).
 */
final class KeyProposals {

	private KeyProposals() {
	}

	/**
	 * The registry keys {@code keys} no other row uses ({@code usedElsewhere}),
	 * sorted by name ignoring case.
	 */
	static List<String> available(Collection<String> keys, Predicate<String> usedElsewhere) {
		return keys.stream().filter(k -> !usedElsewhere.test(k)).sorted(String.CASE_INSENSITIVE_ORDER).toList();
	}

	/**
	 * Whether {@code key} is proposed while {@code typed} is in the editor: any
	 * key for a blank text, else a key containing it (ignoring case).
	 */
	static boolean matches(String key, String typed) {
		if (typed == null || typed.isBlank())
			return true;
		return key.toLowerCase(Locale.ROOT).contains(typed.strip().toLowerCase(Locale.ROOT));
	}
}
