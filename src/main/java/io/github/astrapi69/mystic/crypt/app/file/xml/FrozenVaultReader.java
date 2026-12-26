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

import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.vault.frozen.FrozenVault;
import io.github.astrapi69.mystic.crypt.vault.frozen.FrozenVaultConverter;
import io.github.astrapi69.mystic.crypt.vault.frozen.FrozenVaultXml;

/**
 * Reads the xml of a vault that a release before 9.0 wrote, through frozen copies of every type the
 * xml names (#866, docs/decisions/vault-content-format-9.0-2026-11-10.md, section 6).
 * <p>
 * It is not in use yet: until 9.0 writes the new format, {@link VaultXmlCodec} reads and writes.
 * The two give the same model for every vault, which {@code FrozenVaultReaderTest} holds.
 */
public final class FrozenVaultReader
{

	private FrozenVaultReader()
	{
	}

	/**
	 * Reads the application's model out of the xml of an old vault
	 *
	 * @param xml
	 *            the xml; it is read, not modified, and stays the caller's to overwrite
	 * @return the model
	 * @throws VaultHoldsAForeignTypeException
	 *             when the xml names a type no vault holds; that type is not built
	 * @throws VaultContentUnreadableException
	 *             when the xml cannot be read for any other reason
	 */
	public static ApplicationModelBean toModel(final char[] xml)
	{
		return VaultXmlReading.read(xml, FrozenVaultXml::newXStream, FrozenVault.class,
			FrozenVaultConverter::toModel);
	}
}
