/**
 * The MIT License
 *
 * Copyright (C) 2015 Asterios Raptis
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
package io.github.astrapi69.mystic.crypt.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Which versions of the plugin API a plugin works with, by what its descriptor states (#1092)
 */
class PluginApiVersionTest
{

	@ParameterizedTest(name = "a plugin that states \"{0}\" with the API {1}: {2}")
	@CsvSource(delimiter = '|', textBlock = """
		# up to the next major version, the form the plugins of this project use
		^1.0.0           | 1.0.0 | true
		^1.0.0           | 1.7.3 | true
		^1.0.0           | 2.0.0 | false
		^1.2.0           | 1.1.9 | false
		^2.0.0           | 1.9.9 | false
		# other ranges
		>=1.0.0 & <2.0.0 | 1.9.9 | true
		>=1.0.0 & <2.0.0 | 2.0.0 | false
		1.x              | 1.4.0 | true
		# a bare version is the lowest one, as pf4j's documentation says
		1.2.0            | 1.2.0 | true
		1.2.0            | 2.0.0 | true
		1.2.0            | 1.1.9 | false
		# a plugin that states nothing works with every version
		*                | 7.0.0 | true
		''               | 7.0.0 | true
		'  '             | 7.0.0 | true
		'  ^1.0.0 '      | 1.0.0 | true
		# what is no range says nothing about the plugin
		not a range      | 1.0.0 | false
		^                | 1.0.0 | false
		""")
	@DisplayName("a plugin fits when the version of the API is in the range it states")
	void isIn_followsTheRange(final String requires, final String apiVersion, final boolean fits)
	{
		assertEquals(fits, PluginApiVersion.isIn(requires, apiVersion));
	}
}
