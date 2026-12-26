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
package io.github.astrapi69.mystic.crypt.vault.frozen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.app.file.xml.VaultXmlCodec;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;

/**
 * What an old vault's xml holds arrives in the application's model: compared through the xml the
 * application writes from it, which names every stored field
 */
class FrozenVaultConverterTest
{

	private static String xmlOf(final ApplicationModelBean model)
	{
		return new String(VaultXmlCodec.toXml(model));
	}

	private static ApplicationModelBean throughTheCopies(final String xml)
	{
		return FrozenVaultConverter.toModel((FrozenVault)FrozenVaultXml.newXStream().fromXML(xml));
	}

	@Test
	@DisplayName("a vault in which every field is set comes back with every field")
	void everyField_arrives()
	{
		String xml = xmlOf(AVaultWithEveryField.model());

		assertEquals(xml, xmlOf(throughTheCopies(xml)));
	}

	@Test
	@DisplayName("what a vault does not hold stays null, also where the model's constructor sets a value")
	void whatIsMissing_staysNull()
	{
		ApplicationModelBean model = throughTheCopies(
			"<io.github.astrapi69.mystic.crypt.ApplicationModelBean><masterPwFileModelBean/>"
				+ "</io.github.astrapi69.mystic.crypt.ApplicationModelBean>");

		assertNull(model.getRootTreeAsMap());
		assertNull(model.getDataOfNodes());
		assertNull(model.getLastId());
		assertNull(model.getFormatVersion(), "a vault without the attribute is one up to 8.5.1");
		assertNotNull(model.getMasterPwFileModelBean());
		assertNull(model.getMasterPwFileModelBean().getApplicationFilePaths());
		assertNull(model.getMasterPwFileModelBean().getKeyFilePaths());
	}

	@Test
	@DisplayName("no vault gives no model")
	void nothing_staysNothing()
	{
		assertNull(FrozenVaultConverter.toModel(null));
	}

	@Test
	@DisplayName("an entry that stands in two places of the vault is one entry of the model, not two")
	void anEntryInTwoPlaces_staysOneEntry()
	{
		ApplicationModelBean model = AVaultWithEveryField.model();
		MysticCryptEntryModelBean shared = model.getRootTreeAsMap().get(4L).getValue()
			.getDefaultContent().get(0);
		model.getDataOfNodes().get(4L).add(shared);

		ApplicationModelBean read = throughTheCopies(xmlOf(model));

		assertSame(read.getRootTreeAsMap().get(4L).getValue().getDefaultContent().get(0),
			read.getDataOfNodes().get(4L).get(1));
	}

	@Test
	@DisplayName("characters and attachments are handed over, so no second copy of a secret is left behind")
	void secrets_areHandedOver_notCopied()
	{
		FrozenVault vault = (FrozenVault)FrozenVaultXml.newXStream()
			.fromXML(xmlOf(AVaultWithEveryField.model()));
		FrozenEntry entry = vault.dataOfNodes.get(4L).get(0);

		MysticCryptEntryModelBean converted = FrozenVaultConverter.toModel(vault).getDataOfNodes()
			.get(4L).get(0);

		assertSame(entry.password, converted.getPassword());
		assertSame(entry.notes, converted.getNotes());
		assertSame(entry.resources.get(0).content, converted.getResources().get(0).getContent());
	}

	static Stream<Named<Object>> whatAGroupCouldHold()
	{
		return Stream.of(Named.of("a text", "a text"), Named.of("a number", 3),
			Named.of("a yes or no", true),
			Named.of("a list", new ArrayList<>(List.of("a text in a list"))),
			Named.of("an entry", AVaultWithEveryField.entry(1, "the bank")),
			Named.of("a property", AVaultWithEveryField.property()),
			Named.of("an attachment", AVaultWithEveryField.attachment()),
			Named.of("a group", AVaultWithEveryField.group()),
			Named.of("a node", AVaultWithEveryField.node()),
			Named.of("a vault", AVaultWithEveryField.model()));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("whatAGroupCouldHold")
	@DisplayName("a value of any type a vault names is that type in the model, wherever a group holds it")
	void aPropertyOfAGroup_isOfItsTypeInTheModel(final Object value)
	{
		ApplicationModelBean model = AVaultWithEveryField.model();
		model.getRootTreeAsMap().get(4L).getValue().setProperties(new LinkedHashMap<>());
		model.getRootTreeAsMap().get(4L).getValue().getProperties().put("a name", value);
		String xml = xmlOf(model);

		ApplicationModelBean read = throughTheCopies(xml);

		assertSame(value.getClass(),
			read.getRootTreeAsMap().get(4L).getValue().getProperties().get("a name").getClass());
		assertEquals(xml, xmlOf(read));
	}
}
