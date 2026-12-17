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
package io.github.astrapi69.mystic.crypt.vault.limits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.github.astrapi69.mystic.crypt.vault.content.VaultContentLimits;

/** The report puts each number next to its starting value and names nothing of a vault. */
class VaultLimitsReportTest
{

	@ParameterizedTest(name = "{0} of {1} is {2}")
	@CsvSource({ "0, 100, '0.00 %'", "1, 3, '33.33 %'", "50, 100, '50.00 %'",
			"100, 100, '100.00 %'", "150, 100, '150.00 %'" })
	@DisplayName("share gives the part of the starting value a measured number uses, above 100 when it is over")
	void share_ofAStartingValue_isInPercent(final long measured, final long startingValue,
		final String expected)
	{
		assertEquals(expected, VaultLimitsReport.share(measured, startingValue));
	}

	@Test
	@DisplayName("lines name each quantity with its measured number and the starting value of decision 19")
	void lines_ofAMeasurement_showEachNumberNextToItsStartingValue()
	{
		VaultLimitsMeasurement measurement = new VaultLimitsMeasurement(1_048_576L, 27,
			"entries[].password", 2, 3, 4, 5, 6, 7, 8, 9L, 10L);

		List<String> lines = VaultLimitsReport.lines(measurement,
			VaultContentLimits.STARTING_VALUES);

		assertTrue(lines.stream().anyMatch(line -> line.startsWith("JSON document, bytes")
			&& line.contains("1048576") && line.contains("67108864") && line.contains("1.56 %")),
			lines.toString());
		assertTrue(lines.stream().anyMatch(line -> line.startsWith("groups (maxGroups)")
			&& line.contains(" 2 ") && line.contains("200000")), lines.toString());
		assertTrue(
			lines.stream().anyMatch(
				line -> line.startsWith("all attachments") && line.contains("1073741824")),
			lines.toString());
		assertEquals("the longest string sits in the member kind: entries[].password",
			lines.getLast());
		assertTrue(lines.contains(VaultLimitsReport.COVERED), lines.toString());
		assertEquals(14, lines.size(),
			"a header, eleven quantities, the members covered and the member kind");
	}
}
