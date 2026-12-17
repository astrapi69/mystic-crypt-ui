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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.collection.pair.KeyValuePair;
import io.github.astrapi69.file.create.model.FileContentInfo;
import io.github.astrapi69.gen.tree.BaseTreeNode;
import io.github.astrapi69.gen.tree.convert.BaseTreeNodeTransformer;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.vault.content.MappingContext;
import io.github.astrapi69.mystic.crypt.vault.content.VaultContentMapper;
import io.github.astrapi69.mystic.crypt.vault.content.VaultMappingException;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * A refusal is told by its kind; the text of a message, which can name the vault's content, is not.
 */
class RefusalKindTest
{

	@ParameterizedTest(name = "{0}")
	@CsvSource(delimiter = '|', value = {
			"the group Sensitive holds dateTimesOfModification (key set, 2 values), which the 9.0 document does not carry; the migration is refused"
				+ "|an entry holds dateTimesOfModification, which the 9.0 document does not carry (decision 21)",
			"the group Sensitive carries the property \"Secret key\", which no code of this application writes and the 9.0 document cannot carry; the migration is refused"
				+ "|a group carries a property the 9.0 document cannot carry",
			"the root node reaches 2 of the 3 nodes; an orphan or a cycle is refused"
				+ "|the tree holds an orphan or a cycle",
			"the tree reaches the node 4 twice; a cycle is refused|the tree reaches a node twice",
			"the group Sensitive holds an empty attachment slot; the migration is refused"
				+ "|an entry holds an empty attachment slot" })
	@DisplayName("of names the kind of a refusal of the mapper by the fixed wording, without the group name or the key in it")
	void of_aRefusalOfTheMapper_isNamedByItsKindAlone(final String message, final String kind)
	{
		String label = RefusalKind.of(new VaultMappingException(message));

		assertEquals(kind, label);
		assertFalse(label.contains("Sensitive") || label.contains("Secret key"), label);
	}

	@Test
	@DisplayName("a refusal of a wording the tool does not know is not printed, whatever the message holds")
	void of_aRefusalOfAnUnknownWording_isUnnamedAndQuotesNothing()
	{
		String label = RefusalKind.of(
			new VaultMappingException("the creationTime of the group Sensitive is out of range"));

		assertEquals(RefusalKind.UNNAMED, label);
		assertFalse(label.contains("Sensitive"), label);
	}

	@Test
	@DisplayName("a refusal without a message is unnamed")
	void of_aRefusalWithoutAMessage_isUnnamed()
	{
		assertEquals(RefusalKind.UNNAMED, RefusalKind.of(new VaultMappingException(null)));
	}

	private static MysticCryptEntryModelBean entry()
	{
		return MysticCryptEntryModelBean.builder().title("an entry".toCharArray()).build();
	}

	/** A model whose one group, named so that a leak would show, holds the given content. */
	@SuppressWarnings({ "unchecked", "rawtypes" })
	private static ApplicationModelBean modelWith(final Object content,
		final Consumer<ApplicationModelBean> change)
	{
		GenericTreeElement element = GenericTreeElement.builder().name("Sensitive").build();
		element.setDefaultContent(content);
		BaseTreeNode root = BaseTreeNode.builder().id(1L).value(element).leaf(false).build();
		ApplicationModelBean model = ApplicationModelBean.builder()
			.rootTreeAsMap(BaseTreeNodeTransformer.toKeyMap(root)).lastId(1L).build();
		change.accept(model);
		return model;
	}

	static Stream<Arguments> refusalsOfTheRealMapper()
	{
		MysticCryptEntryModelBean emptyPropertySlot = entry();
		emptyPropertySlot
			.setProperties(new ArrayList<>(Arrays.asList((KeyValuePair<String, String>)null)));
		MysticCryptEntryModelBean emptyAttachmentSlot = entry();
		emptyAttachmentSlot.setResources(new ArrayList<>(Arrays.asList((FileContentInfo)null)));
		return Stream.of(Arguments.of("an empty property slot",
			modelWith(new ArrayList<>(List.of(emptyPropertySlot)), model -> {
			}), "an entry holds an empty property slot"), Arguments.of("an empty attachment slot",
				modelWith(new ArrayList<>(List.of(emptyAttachmentSlot)), model -> {
				}), "an entry holds an empty attachment slot"),
			Arguments.of("a content that is no list", modelWith("text", model -> {
			}), "a group holds a content that is no list of entries"), Arguments.of(
				"an element that is no entry", modelWith(new ArrayList<>(List.of("x")), model -> {
				}), "a group holds an element that is no entry"),
			Arguments.of("an empty entry slot",
				modelWith(new ArrayList<>(Arrays.asList((Object)null)), model -> {
				}), "an entry slot is empty"),
			Arguments.of("entries under a node that names no group",
				modelWith(new ArrayList<>(),
					model -> model.setDataOfNodes(Map.of(99L, List.of(entry())))),
				"dataOfNodes holds entries under a node that names no group"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("refusalsOfTheRealMapper")
	@DisplayName("of names the kind of a refusal that the real mapper throws on a model built here, so a changed wording of the mapper breaks this test and not the label")
	void of_aRefusalOfTheRealMapper_isNamedAndQuotesNoGroupName(final String name,
		final ApplicationModelBean model, final String kind)
	{
		AtomicLong counter = new AtomicLong();
		MappingContext context = new MappingContext(java.time.Instant.parse("2026-12-17T10:00:00Z"),
			() -> new UUID(5L, counter.incrementAndGet()));

		VaultMappingException refusal = assertThrows(VaultMappingException.class,
			() -> VaultContentMapper.toDocument(model, context), name);

		assertEquals(kind, RefusalKind.of(refusal), refusal.getMessage());
	}
}
