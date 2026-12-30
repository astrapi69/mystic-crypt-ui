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

import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.mystic.crypt.vault.container.ContainerFormatException;
import io.github.astrapi69.mystic.crypt.vault.container.ContainerReader;
import io.github.astrapi69.mystic.crypt.vault.container.ContainerVerdict;
import io.github.astrapi69.mystic.crypt.vault.container.ReadContainer;
import io.github.astrapi69.mystic.crypt.vault.content.VaultContentLimits;
import io.github.astrapi69.mystic.crypt.vault.content.VaultContentMapper;
import io.github.astrapi69.mystic.crypt.vault.content.VaultMappingException;

/**
 * Opens a vault in format 9.0, whose envelope holds the container of docs/vault-container-9.0.md
 * (#866). This version of the application reads that format and does not write it: the model says
 * which version it was read from, and {@link ReadOnlyVault} keeps it from being changed and saved.
 * What the container holds and the model has no place for is not kept, since no save would use it.
 */
final class VaultContainerOpening
{

	private VaultContainerOpening()
	{
	}

	/**
	 * The model of the vault a container holds. What was read on the way to it is overwritten; the
	 * container stays the caller's to overwrite
	 *
	 * @param container
	 *            the bytes of the container
	 * @param signIn
	 *            the sign-in data of the variant the vault was opened with, which the container
	 *            does not hold
	 * @return the model, which is read-only
	 * @throws VaultOfANewerVersionException
	 *             when the container is of a newer major version
	 * @throws VaultContentUnreadableException
	 *             when the container is refused for any other reason
	 */
	static ApplicationModelBean toModel(final byte[] container, final MasterPwFileModelBean signIn)
	{
		return toModel(read(container), ContainerReader.versionOf(container), signIn);
	}

	/**
	 * The model of what was read out of a container, which holds copies of its own: what was read
	 * is overwritten
	 *
	 * @param read
	 *            what was read out of the container; overwritten
	 * @param version
	 *            the version the container names
	 * @param signIn
	 *            the sign-in data of the variant the vault was opened with
	 * @return the model
	 * @throws VaultContentUnreadableException
	 *             when the content has no model
	 */
	static ApplicationModelBean toModel(final ReadContainer read, final String version,
		final MasterPwFileModelBean signIn)
	{
		try
		{
			ApplicationModelBean applicationModelBean = VaultContentMapper
				.toModel(read.document(), read.blobs(), signIn).model();
			applicationModelBean.setContainerVersion(version);
			return applicationModelBean;
		}
		catch (VaultMappingException noModel)
		{
			throw new VaultContentUnreadableException(noModel, false);
		}
		finally
		{
			read.wipe();
		}
	}

	private static ReadContainer read(final byte[] container)
	{
		try
		{
			return ContainerReader.read(container, VaultContentLimits.STARTING_VALUES);
		}
		catch (ContainerFormatException refusal)
		{
			throw refusal.verdict() == ContainerVerdict.NEWER_MAJOR
				? new VaultOfANewerVersionException(ContainerReader.versionOf(container), refusal)
				: VaultContentUnreadableException.ofAContainer(refusal);
		}
	}
}
