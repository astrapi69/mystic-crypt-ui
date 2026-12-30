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
package io.github.astrapi69.mystic.crypt.vault;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.gen.tree.TreeIdNode;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * A node added to a vault gets a number no other node of its tree has. Two nodes under one number
 * are what the tree cannot be stored with
 */
class NodeNumbersTest
{

	static Stream<Arguments> vaults()
	{
		return Stream.of(//
			Arguments.of("a new vault without a node", null, List.of(), 0L),
			Arguments.of("a new vault whose tree was never made", null, null, 0L),
			Arguments.of("nodes were added one after the other", 2L, List.of(0L, 1L, 2L), 3L),
			Arguments.of("a duplicate was made and its numbers were not recorded", 1L,
				List.of(0L, 1L, 2L, 3L), 4L),
			Arguments.of("the node added last was deleted again", 3L, List.of(0L, 1L), 4L),
			Arguments.of("no number was ever recorded", null, List.of(0L, 7L, 3L), 8L),
			Arguments.of("a number was recorded and no tree is there", 5L, null, 6L));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("vaults")
	@DisplayName("the next node gets a number above every one in use")
	void generatorFor_startsAboveEveryNumberInUse(final String name, final Long lastRecorded,
		final List<Long> numbersInTheTree, final long expected)
	{
		ApplicationModelBean vault = ApplicationModelBean.builder().build();
		vault.setLastId(lastRecorded);
		vault.setRootTreeAsMap(numbersInTheTree == null ? null : treeWith(numbersInTheTree));

		assertEquals(expected, NodeNumbers.generatorFor(vault).getNextId());
	}

	private static Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> treeWith(
		final List<Long> numbers)
	{
		Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> tree = new HashMap<>();
		numbers.forEach(number -> tree.put(number,
			TreeIdNode.<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> builder()
				.id(number).build()));
		return tree;
	}
}
