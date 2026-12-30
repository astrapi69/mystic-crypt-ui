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
package io.github.astrapi69.mystic.crypt.app.file.xml;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.security.Security;
import java.util.List;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.github.astrapi69.gen.tree.BaseTreeNode;
import io.github.astrapi69.gen.tree.convert.BaseTreeNodeTransformer;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * The groups of a database stand in the file in the order the tree shows them, so an order chosen
 * with "Move up" and "Move down" is there again when the database is opened (#1597). It is measured
 * with a real file, written and read through the application's own password paths.
 * <p>
 * The numbers of the groups are what the order was lost to: small ones came back ascending, which
 * is the order the groups were created in, larger ones in no order at all.
 */
class TheOrderOfTheGroupsIsKeptInTheFileTest
{

	@BeforeAll
	static void registerBouncyCastle()
	{
		if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null)
		{
			Security.addProvider(new BouncyCastleProvider());
		}
	}

	@ParameterizedTest(name = "{0}: {1}")
	@CsvSource({ "no group was moved, 2 3 4 5", "one group was moved up, 2 3 5 4",
			"every group was moved, 5 4 3 2",
			"one group was moved up among large numbers, 2 33 17 40",
			"no group was moved among large numbers, 2 17 33 40", "there is a single group, 2" })
	void theGroupsComeBackInTheOrderTheyStoodIn(final String situation, final String numbers,
		@TempDir final File directory)
	{
		List<Long> shown = List.of(numbers.split(" ")).stream().map(Long::valueOf).toList();
		char[] password = TestPasswords.throwawayChars();

		ApplicationModelBean reopened = SampleVaults
			.open(SampleVaults.save(vaultWithGroups(shown), directory, password), password);

		assertEquals(shown,
			BaseTreeNodeTransformer.getRoot(reopened.getRootTreeAsMap()).getChildren().stream()
				.map(BaseTreeNode::getId).toList(),
			situation + ": the groups come back in the order they stood in when it was saved");
	}

	private static ApplicationModelBean vaultWithGroups(final List<Long> numbers)
	{
		BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> root = node(1L,
			null);
		numbers.forEach(number -> root.addChild(node(number, root)));
		return ApplicationModelBean.builder().rootTreeAsMap(BaseTreeNodeTransformer.toKeyMap(root))
			.lastId(numbers.stream().mapToLong(Long::longValue).max().orElseThrow()).build();
	}

	private static BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> node(
		final long number,
		final BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> parent)
	{
		return BaseTreeNode.<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> builder()
			.id(number).value(SampleVaults.group("group " + number, List.of())).parent(parent)
			.leaf(false).build();
	}
}
