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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.thoughtworks.xstream.security.ForbiddenClassException;

/** The names in an old vault's xml, and what each of them is read into */
class FrozenVaultXmlTest
{

	private static final String ROOT = "io.github.astrapi69.mystic.crypt.ApplicationModelBean";

	static Stream<Arguments> namesInOldVaults()
	{
		return Stream.of(Arguments.of(ROOT, FrozenVault.class),
			Arguments.of("io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean",
				FrozenEntry.class),
			Arguments.of("io.github.astrapi69.gen.tree.TreeIdNode", FrozenTreeNode.class),
			Arguments.of("io.github.astrapi69.swing.renderer.tree.GenericTreeElement",
				FrozenTreeElement.class),
			Arguments.of("io.github.astrapi69.swing.tree.GenericTreeElement",
				FrozenTreeElement.class),
			Arguments.of("io.github.astrapi69.collection.pair.KeyValuePair", FrozenProperty.class),
			Arguments.of("io.github.astrapi69.file.create.model.FileContentInfo",
				FrozenAttachment.class),
			Arguments.of("io.github.astrapi69.file.create.FileContentInfo",
				FrozenAttachment.class));
	}

	private static Object read(final String xml)
	{
		return FrozenVaultXml.newXStream().fromXML(xml);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("namesInOldVaults")
	@DisplayName("a name an old vault holds is read into its frozen copy")
	void aNameOfAnOldVault_isReadIntoItsCopy(final String name, final Class<?> copy)
	{
		assertSame(copy, read("<" + name + "/>").getClass());
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "java.util.concurrent.atomic.AtomicBoolean", "java.io.File",
			"io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean",
			"io.github.astrapi69.mystic.crypt.vault.frozen.FrozenSignIn" })
	@DisplayName("a type that no vault names is refused")
	void aTypeNoVaultNames_isRefused(final String name)
	{
		assertThrows(ForbiddenClassException.class, () -> read("<" + name + "/>"));
	}

	@Test
	@DisplayName("an element that no release up to today writes is skipped, and what follows it is read")
	void anUnknownElement_isSkipped()
	{
		FrozenVault vault = (FrozenVault)read("<" + ROOT + " formatVersion=\"3\"><ofALaterRelease>"
			+ "<name>x</name></ofALaterRelease><lastId>7</lastId></" + ROOT + ">");

		assertEquals(7L, vault.lastId);
		assertEquals(3, vault.formatVersion);
	}

	@Test
	@DisplayName("a vault without a format version has none, and nothing is made up for it")
	void aVaultWithoutAFormatVersion_hasNone()
	{
		assertNull(((FrozenVault)read("<" + ROOT + "/>")).formatVersion);
	}
}
