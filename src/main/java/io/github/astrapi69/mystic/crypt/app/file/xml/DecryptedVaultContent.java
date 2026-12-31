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

import java.io.IOException;
import java.util.Base64;
import java.util.List;

import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.io.FilteredDeserialization;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.mystic.crypt.secret.SecretBuffers;
import io.github.astrapi69.mystic.crypt.vault.container.ContainerReader;

/**
 * What an authenticated envelope held, turned into the model of the vault: the xml of the releases
 * before 9.0, or the container of format 9.0 (#866). Every method here takes over the array it is
 * given and overwrites it, whether it reads the content or refuses it. The bytes of an xml are also
 * let go before the xml is parsed: the parsing needs the most memory of an opening, and a vault
 * near the limit of the heap opens only without them.
 */
final class DecryptedVaultContent
{

	private DecryptedVaultContent()
	{
	}

	/**
	 * The model of a database of the master password alone: its xml in UTF-8, or a container
	 *
	 * @param content
	 *            what the envelope of the password held; overwritten
	 * @return the model
	 */
	static ApplicationModelBean behindThePassword(byte[] content)
	{
		if (ContainerReader.isContainer(content))
		{
			return ofTheContainer(content,
				MasterPwFileModelBean.builder().withMasterPw(true).build());
		}
		char[] xml = charactersOf(content);
		// not a leftover: the array has to be gone while the xml is parsed, see the class comment
		content = null;
		return ofTheXml(xml);
	}

	/**
	 * The model of a database of the key file alone: its xml as a serialized text, or a container
	 * as it is
	 *
	 * @param content
	 *            what the envelope of the key file held; overwritten
	 * @return the model
	 * @throws VaultNeedsItsPasswordException
	 *             if the content is the password layer of a database with both factors
	 * @throws VaultFormatUnknownException
	 *             if the content is neither a container nor a serialized text
	 */
	static ApplicationModelBean behindTheKeyFile(byte[] content)
	{
		if (ContainerReader.isContainer(content))
		{
			return ofTheContainer(content,
				MasterPwFileModelBean.builder().withKeyFile(true).build());
		}
		if (PasswordVaultFormat.isCurrentFormat(content))
		{
			SecretBuffers.wipe(content);
			throw new VaultNeedsItsPasswordException();
		}
		String xml = serializedTextIn(content);
		// not a leftover: the array has to be gone while the xml is parsed, see the class comment
		content = null;
		return ofTheTextBehindTheKeyFile(xml);
	}

	/**
	 * The model of a database of the key file alone from the text its key file opened: the xml. The
	 * password layer of a database with both factors lies in the same place as Base64 text, which
	 * no xml is
	 *
	 * @param text
	 *            what the key file opened
	 * @return the model
	 * @throws VaultNeedsItsPasswordException
	 *             if the text is a password layer
	 */
	static ApplicationModelBean ofTheTextBehindTheKeyFile(final String text)
	{
		if (isAPasswordLayerBeforeNine(text))
		{
			throw new VaultNeedsItsPasswordException();
		}
		return ofTheXml(text.toCharArray());
	}

	private static boolean isAPasswordLayerBeforeNine(final String text)
	{
		try
		{
			return Base64.getDecoder().decode(text).length > 0;
		}
		catch (IllegalArgumentException noBase64)
		{
			return false;
		}
	}

	/**
	 * The model of a database of format 9.0 with a password and a key file: the container that its
	 * password layer held, which lies in the envelope of the key file. No version wrote anything
	 * else into that layer, so anything else is refused
	 *
	 * @param content
	 *            what the password layer held; overwritten
	 * @return the model
	 * @throws VaultFormatUnknownException
	 *             if it is no container
	 */
	static ApplicationModelBean behindBothFactors(final byte[] content)
	{
		if (!ContainerReader.isContainer(content))
		{
			SecretBuffers.wipe(content);
			throw VaultFormatUnknownException.ofAPasswordLayerWithoutAContainer();
		}
		return ofTheContainer(content,
			MasterPwFileModelBean.builder().withMasterPw(true).withKeyFile(true).build());
	}

	/**
	 * The text behind a key file where a password layer of a release before 9.0 is expected. The
	 * container of format 9.0 is none: only a database of the key file alone holds it right there,
	 * and says so
	 *
	 * @param content
	 *            what the envelope of the key file held; overwritten
	 * @return the text
	 * @throws VaultOpensWithTheKeyFileAloneException
	 *             when it is a container
	 * @throws VaultFormatUnknownException
	 *             if the content is no serialized text either
	 */
	static String textBehindTheKeyFile(final byte[] content)
	{
		if (ContainerReader.isContainer(content))
		{
			SecretBuffers.wipe(content);
			throw new VaultOpensWithTheKeyFileAloneException();
		}
		return serializedTextIn(content);
	}

	/**
	 * The model an xml holds, read through the codec, which skips an element it does not know
	 * instead of failing into "Password is not valid" (#402)
	 *
	 * @param xml
	 *            the decrypted xml; overwritten
	 * @return the model
	 */
	static ApplicationModelBean ofTheXml(final char[] xml)
	{
		try
		{
			return VaultXmlCodec.toModel(xml);
		}
		finally
		{
			SecretBuffers.wipe(xml);
		}
	}

	private static ApplicationModelBean ofTheContainer(final byte[] container,
		final MasterPwFileModelBean signIn)
	{
		try
		{
			return VaultContainerOpening.toModel(container, signIn);
		}
		finally
		{
			SecretBuffers.wipe(container);
		}
	}

	private static char[] charactersOf(final byte[] utf8)
	{
		try
		{
			return SecretBuffers.fromUtf8(utf8);
		}
		finally
		{
			SecretBuffers.wipe(utf8);
		}
	}

	/**
	 * The text the releases before 9.0 serialized into the envelope of a key file, and no object of
	 * another type. The key file opened that envelope and it authenticates its content, so whatever
	 * else is in there is no format this version reads, and the file is still a database (#866)
	 */
	private static String serializedTextIn(final byte[] stream)
	{
		try
		{
			return FilteredDeserialization.deserialize(stream, String.class,
				FilteredDeserialization.allowing(List.of(String.class)));
		}
		catch (IOException | ClassNotFoundException noSerializedText)
		{
			throw new VaultFormatUnknownException(noSerializedText);
		}
		finally
		{
			SecretBuffers.wipe(stream);
		}
	}
}
