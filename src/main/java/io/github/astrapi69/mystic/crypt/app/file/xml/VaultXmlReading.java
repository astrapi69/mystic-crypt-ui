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
package io.github.astrapi69.mystic.crypt.app.file.xml;

import java.io.CharArrayReader;
import java.util.function.Function;
import java.util.function.Supplier;

import com.thoughtworks.xstream.XStream;
import com.thoughtworks.xstream.core.util.HierarchicalStreams;
import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.xml.XppDriver;
import com.thoughtworks.xstream.security.ForbiddenClassException;

import io.github.astrapi69.xstream.factory.XStreamFactory;

/**
 * Reads the xml of a vault with a given configuration and tells every failure the same way,
 * whatever the xml is read into: the application's model ({@link VaultXmlCodec}) or the frozen
 * copies of an old vault ({@link FrozenVaultReader})
 */
final class VaultXmlReading
{

	private VaultXmlReading()
	{
	}

	/**
	 * Reads the xml and converts what was read
	 *
	 * @param <R>
	 *            the type of the root
	 * @param <M>
	 *            the type the root is converted to
	 * @param xml
	 *            the xml; it is read, not modified, and stays the caller's to overwrite
	 * @param configuration
	 *            hands out an XStream that builds the types of a vault and nothing else
	 * @param root
	 *            the type the root of a vault is read into
	 * @param conversion
	 *            what is made of the root
	 * @return the converted root
	 * @throws VaultHoldsAForeignTypeException
	 *             when the xml names a type no vault holds; that type is not built
	 * @throws VaultContentUnreadableException
	 *             when the xml cannot be read or converted for any other reason
	 */
	static <R, M> M read(final char[] xml, final Supplier<XStream> configuration,
		final Class<R> root, final Function<R, M> conversion)
	{
		try
		{
			return conversion
				.apply(root.cast(configuration.get().fromXML(new CharArrayReader(xml))));
		}
		catch (RuntimeException failure)
		{
			ForbiddenClassException refused = refusalIn(failure);
			boolean atTheRoot = !rootIsTheVault(xml, configuration.get(), root);
			if (refused != null)
			{
				throw new VaultHoldsAForeignTypeException(refused.getMessage(),
					ReaderFailureTrace.of(refused), atTheRoot);
			}
			throw new VaultContentUnreadableException(failure, atTheRoot);
		}
	}

	/**
	 * Whether the root of the document is the vault: the type its name or its class attribute
	 * resolves to is the vault's, as the reader resolves it before it converts anything. Read again
	 * only for a document the reader failed on, through the driver {@code new XStream()} reads
	 * with, which is what {@link XStreamFactory} hands out
	 *
	 * @param xml
	 *            the document
	 * @param xStream
	 *            the configuration the document was read with
	 * @param root
	 *            the type the root of a vault is read into
	 * @return false when the root cannot be read, decoded or resolved, or is of another type
	 */
	private static boolean rootIsTheVault(final char[] xml, final XStream xStream,
		final Class<?> root)
	{
		try
		{
			HierarchicalStreamReader reader = new XppDriver()
				.createReader(new CharArrayReader(xml));
			try
			{
				return root == HierarchicalStreams.readClassType(reader, xStream.getMapper());
			}
			finally
			{
				reader.close();
			}
		}
		catch (RuntimeException notTheVault)
		{
			// a root that cannot be read, decoded or resolved is the answer, not a failure: it is
			// not the vault
			return false;
		}
	}

	/**
	 * The reader's refusal of a type, wherever XStream wrapped it
	 *
	 * @param failure
	 *            what reading threw
	 * @return the refusal, or null when the failure is another one
	 */
	private static ForbiddenClassException refusalIn(final Throwable failure)
	{
		for (Throwable cause = failure; cause != null; cause = cause.getCause())
		{
			if (cause instanceof ForbiddenClassException refused)
			{
				return refused;
			}
		}
		return null;
	}
}
