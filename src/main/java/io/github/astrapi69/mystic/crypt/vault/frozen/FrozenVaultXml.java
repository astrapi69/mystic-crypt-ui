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

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.thoughtworks.xstream.XStream;
import com.thoughtworks.xstream.security.NoTypePermission;

import io.github.astrapi69.xstream.factory.XStreamFactory;

/**
 * How the xml of an old vault is read into the frozen copies (#866). The names are written out here
 * and are the names in the files: no class of the application's model and none of the library that
 * once had the name is asked for it, so a class that moves does not reach an old vault again (#624)
 */
public final class FrozenVaultXml
{

	/**
	 * Every name of a class that a vault's xml holds, and the copy it is read into. The table is
	 * frozen: no vault will ever hold another name of an old release
	 */
	private static final Map<String, Class<?>> NAMES = Map.of(
		"io.github.astrapi69.mystic.crypt.ApplicationModelBean", FrozenVault.class,
		"io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean",
		FrozenEntry.class, "io.github.astrapi69.gen.tree.TreeIdNode", FrozenTreeNode.class,
		"io.github.astrapi69.swing.renderer.tree.GenericTreeElement", FrozenTreeElement.class,
		"io.github.astrapi69.swing.tree.GenericTreeElement", FrozenTreeElement.class,
		"io.github.astrapi69.collection.pair.KeyValuePair", FrozenProperty.class,
		"io.github.astrapi69.file.create.model.FileContentInfo", FrozenAttachment.class,
		"io.github.astrapi69.file.create.FileContentInfo", FrozenAttachment.class);

	/** The types of the JDK a vault's xml names, the same as {@code VaultXmlCodec} admits */
	private static final Class<?>[] TYPES_OF_THE_JDK = { String.class, Boolean.class, Integer.class,
			Long.class, UUID.class, OffsetDateTime.class, List.class, LinkedHashMap.class,
			LinkedHashSet.class };

	private FrozenVaultXml()
	{
	}

	/**
	 * A reader that builds the frozen copies and the few types of the JDK a vault names, and
	 * nothing else. It takes the format version from the root's attribute and skips an element it
	 * does not know, as {@code VaultXmlCodec} does (#402)
	 *
	 * @return the configured instance
	 */
	public static XStream newXStream()
	{
		XStream xStream = XStreamFactory.newXStream();
		xStream.addPermission(NoTypePermission.NONE);
		xStream.allowTypes(TYPES_OF_THE_JDK);
		NAMES.forEach((name, copy) -> {
			xStream.allowTypes(new Class<?>[] { copy });
			xStream.alias(name, copy);
		});
		xStream.useAttributeFor(FrozenVault.class, "formatVersion");
		xStream.ignoreUnknownElements();
		return xStream;
	}
}
