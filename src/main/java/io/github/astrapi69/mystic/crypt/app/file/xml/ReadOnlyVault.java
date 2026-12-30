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

import java.util.Optional;

import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.Messages;

/**
 * Whether the open vault is read-only, and why: it is in a format this version of the application
 * reads and does not write. That is one of two: the container of format 9.0 (#866), or an xml in a
 * format version above {@link VaultXmlCodec#FORMAT_VERSION}, of which reading skipped what this
 * version does not know (#402). Everything that saves or changes a vault asks here, and refuses
 * with the reason.
 */
public final class ReadOnlyVault
{

	private ReadOnlyVault()
	{
	}

	/**
	 * Why the vault is read-only: what the user is told when it opens, and what a refused save or
	 * change says
	 *
	 * @param applicationModelBean
	 *            the model of the vault; null is accepted and is not read-only
	 * @return the reason, naming the format version the vault is in, or empty for a vault this
	 *         version can write
	 */
	public static Optional<String> reasonOf(final ApplicationModelBean applicationModelBean)
	{
		if (applicationModelBean == null)
		{
			return Optional.empty();
		}
		if (applicationModelBean.getContainerVersion() != null)
		{
			return Optional.of(itIsAContainer(applicationModelBean.getContainerVersion()));
		}
		return VaultXmlCodec.isNewerThanThisBuild(applicationModelBean)
			? Optional.of(itsXmlIsNewer(applicationModelBean.getFormatVersion()))
			: Optional.empty();
	}

	// %1$s rather than {0} in both: the bundle lookup formats braces itself and fills them with
	// null

	private static String itIsAContainer(final String version)
	{
		return String.format(Messages.getString("dialog.read.only.container.message",
			"This database is in format version %1$s, which this version of the application reads "
				+ "and does not write. It is open read-only. Open it with a version that writes "
				+ "format version %1$s to change it."),
			version);
	}

	private static String itsXmlIsNewer(final Integer formatVersion)
	{
		return String.format(Messages.getString("dialog.read.only.newer.format.message",
			"This database is in format version %1$s, and this version of the application reads "
				+ "format version %2$s. It is open read-only: saving would remove from the file what "
				+ "this version cannot read. Open it with a version that reads format version %1$s "
				+ "to change it."),
			formatVersion, VaultXmlCodec.FORMAT_VERSION);
	}
}
