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
package io.github.astrapi69.mystic.crypt.plugin.keystore.wizard;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.util.Arrays;

import io.github.astrapi69.mystic.crypt.plugin.keystore.KeyStoreMessages;
import io.github.astrapi69.mystic.crypt.plugin.keystore.KeyStoreSupport;

/**
 * What the "Create Key Store..." wizard does on Finish
 */
public final class KeyStoreCreation
{

	private KeyStoreCreation()
	{
	}

	/**
	 * Creates the key store the wizard was filled in for, with its first key pair when one was
	 * asked for, or nothing: what the steps ask for is checked here too, since Finish works from
	 * every step, and when the creation fails the path is left as it was before
	 *
	 * @param model
	 *            what the wizard has collected
	 * @throws Exception
	 *             if something is missing, the file holds something already, or the store cannot be
	 *             created
	 */
	public static void create(final CreateKeyStoreWizardModel model) throws Exception
	{
		requireComplete(model);
		File file = new File(model.getKeyStoreFilePath().trim());
		KeyStoreSupport.requireFreeFile(file);
		boolean emptyFileWasThere = file.exists();
		try
		{
			createStore(model, file);
		}
		catch (Exception exception)
		{
			leaveAsItWas(file.toPath(), emptyFileWasThere, exception);
			throw exception;
		}
	}

	/**
	 * Whether the Store step has everything: a file, and a password that was typed twice the same
	 *
	 * @param model
	 *            what the wizard has collected
	 * @return true when nothing is missing
	 */
	static boolean isStoreComplete(final CreateKeyStoreWizardModel model)
	{
		return missingForTheStore(model) == null;
	}

	/**
	 * Whether the Entry step has everything: an alias and a certificate subject when a key pair was
	 * asked for
	 *
	 * @param model
	 *            what the wizard has collected
	 * @return true when nothing is missing
	 */
	static boolean isEntryComplete(final CreateKeyStoreWizardModel model)
	{
		return missingForTheEntry(model) == null;
	}

	private static void requireComplete(final CreateKeyStoreWizardModel model)
	{
		String missing = missingForTheStore(model);
		if (missing == null)
		{
			missing = missingForTheEntry(model);
		}
		if (missing != null)
		{
			throw new IllegalStateException(missing);
		}
	}

	private static String missingForTheStore(final CreateKeyStoreWizardModel model)
	{
		if (isBlank(model.getKeyStoreFilePath()))
		{
			return KeyStoreMessages.getString("keystore.wizard.refusal.no.file",
				"choose a file for the new key store");
		}
		if (!Arrays.equals(model.getStorePassword(), model.getStorePasswordRepeated()))
		{
			return KeyStoreMessages.getString("keystore.wizard.refusal.passwords.differ",
				"the two passwords are not the same");
		}
		if (model.getStorePassword().length == 0)
		{
			return KeyStoreMessages.getString("keystore.wizard.refusal.no.password",
				"enter a password for the new key store");
		}
		return null;
	}

	private static String missingForTheEntry(final CreateKeyStoreWizardModel model)
	{
		if (!model.isAddKeyPairNow())
		{
			return null;
		}
		if (isBlank(model.getAlias()))
		{
			return KeyStoreMessages.getString("keystore.wizard.refusal.no.alias",
				"enter an alias for the key pair");
		}
		if (isBlank(model.getDistinguishedName()))
		{
			return KeyStoreMessages.getString("keystore.wizard.refusal.no.distinguished.name",
				"enter a distinguished name for the key pair, for example CN=example.com");
		}
		return null;
	}

	private static boolean isBlank(final String text)
	{
		return text == null || text.isBlank();
	}

	private static void createStore(final CreateKeyStoreWizardModel model, final File file)
		throws Exception
	{
		String password = new String(model.getStorePassword());
		KeyStore keyStore = KeyStoreSupport.create(file, model.getKeystoreType(), password);
		if (model.isAddKeyPairNow())
		{
			KeyStoreSupport.addKeyPair(keyStore, file, password, model.getAlias(),
				model.getDistinguishedName(), model.getKeyAlgorithm());
		}
	}

	/** Takes back what a failed creation wrote; the path was free or held an empty file */
	private static void leaveAsItWas(final Path file, final boolean emptyFileWasThere,
		final Exception reason)
	{
		try
		{
			if (emptyFileWasThere)
			{
				Files.write(file, new byte[0]);
			}
			else
			{
				Files.deleteIfExists(file);
			}
		}
		catch (IOException exception)
		{
			reason.addSuppressed(exception);
		}
	}
}
