/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
 *
 * Permission is hereby granted, free of charge, to any person obtaining
 * a copy of this software and associated documentation files (the
 * "Software"), to deal in the Software without restriction, including
 * without limitation the rights to use, copy, modify, merge, publish,
 * distribute, sublicense, and/or sell copies of the Software, and to
 * permit persons to whom the Software is furnished to do so, subject to
 * the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF
 * MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE
 * LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION
 * OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION
 * WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package io.github.astrapi69.mystic.crypt.plugin.obfuscation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The row the rule tables are made of since {@code KeyValuePair} of the archived silly-bean library
 * left the plugin (#775): what the table models ask of it. What an exported file holds of it is
 * pinned in {@link ObfuscationRuleTableXmlTest}
 */
class RuleTableRowTest
{

	@Test
	@DisplayName("a row gives back the key and the rule it was made of")
	void of_holdsKeyAndRule()
	{
		RuleTableRow<Character, String> row = RuleTableRow.of('a', "q");

		assertEquals('a', row.getKey());
		assertEquals("q", row.getValue());
	}

	@Test
	@DisplayName("the rows of a map come in the map's order, one for every entry")
	void rowsOf_keepsTheOrderOfTheMap()
	{
		Map<Character, String> rulesByKey = new LinkedHashMap<>();
		rulesByKey.put('z', "first");
		rulesByKey.put('a', "second");
		rulesByKey.put('m', "third");

		assertEquals(List.of(RuleTableRow.of('z', "first"), RuleTableRow.of('a', "second"),
			RuleTableRow.of('m', "third")), RuleTableRow.rowsOf(rulesByKey));
	}

	@Test
	@DisplayName("no entry gives no row, and no row gives no rule")
	void anEmptyTable_staysEmpty()
	{
		assertTrue(RuleTableRow.rowsOf(Map.<Character, String> of()).isEmpty());
		assertTrue(RuleTableRow.toMap(List.<RuleTableRow<Character, String>> of()).isEmpty());
	}

	@Test
	@DisplayName("the rules of the rows are found by their key")
	void toMap_findsEveryRuleByItsKey()
	{
		List<RuleTableRow<Character, String>> rows = List.of(RuleTableRow.of('a', "q"),
			RuleTableRow.of('b', "r"));

		assertEquals(Map.of('a', "q", 'b', "r"), RuleTableRow.toMap(rows));
	}

	@Test
	@DisplayName("of two rows with the same key the later one's rule stays")
	void toMap_keepsTheLaterRowOfTwoWithTheSameKey()
	{
		List<RuleTableRow<Character, String>> rows = List.of(RuleTableRow.of('a', "earlier"),
			RuleTableRow.of('b', "r"), RuleTableRow.of('a', "later"));

		assertEquals(Map.of('a', "later", 'b', "r"), RuleTableRow.toMap(rows));
	}

	@Test
	@DisplayName("two rows of the same key and rule are equal and hash alike")
	void rowsOfTheSameKeyAndRule_areEqual()
	{
		assertEquals(RuleTableRow.of('a', "q"), RuleTableRow.of('a', "q"));
		assertEquals(RuleTableRow.of('a', "q").hashCode(), RuleTableRow.of('a', "q").hashCode());
	}

	@ParameterizedTest(name = "{2}")
	@CsvSource({ "b, q, another key", "a, r, another rule" })
	@DisplayName("a row with another key or another rule is another row")
	void aRowThatDiffers_isNotEqual(final char key, final String rule, final String difference)
	{
		assertNotEquals(RuleTableRow.of('a', "q"), RuleTableRow.of(key, rule), difference);
	}

	@Test
	@DisplayName("a row is equal to no other kind of object")
	void aRow_isNotEqualToAnotherKindOfObject()
	{
		assertNotEquals(RuleTableRow.of('a', "q"), Map.entry('a', "q"));
	}
}
