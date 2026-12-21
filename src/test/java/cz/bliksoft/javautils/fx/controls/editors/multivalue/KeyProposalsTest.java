package cz.bliksoft.javautils.fx.controls.editors.multivalue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class KeyProposalsTest {

	@Test
	void sortedWithoutTheKeysOfOtherRows() {
		assertEquals(List.of("darkness", "dpi", "labelTop", "Port"), KeyProposals
				.available(List.of("Port", "labelTop", "host", "dpi", "darkness"), k -> k.equals("host")));
	}

	@Test
	void typedTextMatchesAnyPartIgnoringCase() {
		assertTrue(KeyProposals.matches("labelTop", "top"));
		assertTrue(KeyProposals.matches("topAdjust", "TOP"));
		assertTrue(KeyProposals.matches("darkness", " "));
		assertTrue(KeyProposals.matches("darkness", null));
		assertFalse(KeyProposals.matches("darkness", "speed"));
	}
}
