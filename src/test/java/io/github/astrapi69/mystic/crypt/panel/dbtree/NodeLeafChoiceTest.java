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
package io.github.astrapi69.mystic.crypt.panel.dbtree;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * A node with children is never made a leaf, whatever the edit dialog asked for.
 */
class NodeLeafChoiceTest
{

	@ParameterizedTest(name = "{0}")
	@DisplayName("what an edit may make of a node")
	@CsvSource({ "a leaf stays a leaf without children,true,0,true,false",
			"a folder without children becomes a leaf,true,0,true,false",
			"a folder without children stays a folder,false,0,false,false",
			"a folder with children is refused the leaf,true,3,false,true",
			"a folder with one child is refused the leaf,true,1,false,true",
			"a folder with children stays a folder,false,5,false,false" })
	void theChoice_isTakenOnlyWhereTheNodeHasNoChildren(String description, boolean requestedLeaf,
		int childCount, boolean expectedLeaf, boolean expectedRefusal)
	{
		assertEquals(expectedLeaf, NodeLeafChoice.leafAfterEdit(requestedLeaf, childCount),
			description);
		assertEquals(expectedRefusal, NodeLeafChoice.isRefused(requestedLeaf, childCount),
			description);
	}
}
