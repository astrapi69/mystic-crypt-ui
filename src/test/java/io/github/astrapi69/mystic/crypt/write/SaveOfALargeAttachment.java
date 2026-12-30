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
package io.github.astrapi69.mystic.crypt.write;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import io.github.astrapi69.file.create.model.FileContentInfo;
import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.app.file.xml.SampleVaults;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.mystic.crypt.provider.SecurityProviderSupport;

/**
 * Saves a vault, puts an attachment of 32 MiB into it and saves it again, as a program of its own:
 * {@link ASaveWithoutEnoughMemoryTest} gives it a heap that holds the vault and not the save. It
 * prints what a user would be told, and what the vault is afterwards
 */
final class SaveOfALargeAttachment
{

	private static final int MEBIBYTE = 1024 * 1024;

	private SaveOfALargeAttachment()
	{
	}

	/**
	 * @param args
	 *            the file of the vault and, for a "Save As", the file to save it to
	 */
	public static void main(final String[] args)
	{
		SecurityProviderSupport.ensureBouncyCastle();
		File opened = new File(args[0]);
		List<MysticCryptEntryModelBean> bank = new ArrayList<>();
		ApplicationModelBean vault = SampleVaults.aVaultWith(bank::add);
		MasterPwFileModelBean signedInWith = MasterPwFileModelBean.builder().withMasterPw(true)
			.masterPw(TestPasswords.throwawayChars())
			.applicationFileInfo(FileInfo.toFileInfo(opened)).build();
		vault.setMasterPwFileModelBean(signedInWith);
		say("the first save", GuardedSave.writeOrTell(vault, new Spoken()));
		say("the first file", opened.length());

		byte[] scan = new byte[32 * MEBIBYTE];
		new Random(1).nextBytes(scan);
		bank.getFirst().getResources()
			.add(FileContentInfo.builder().name("scan.pdf").content(scan).build());
		vault.setDirty(true);
		say("the second save",
			args.length == 1
				? GuardedSave.writeOrTell(vault, new Spoken())
				: GuardedSave.writeToOrTell(vault, new File(args[1]), new Spoken()));

		say("unsaved changes", vault.isDirty());
		say("the file of the vault", signedInWith.getApplicationFileInfo().toFile().getName());
	}

	private static void say(final String what, final Object value)
	{
		System.out.println(what + ": " + value);
	}

	/** Prints what a dialog would show */
	private static final class Spoken implements FailedWriteReport
	{

		@Override
		public void databaseNotSaved(final String file, final String reason)
		{
			say("the user is told", new File(file).getName() + " | " + reason);
		}

		@Override
		public void databaseNotCreated(final String file, final String reason)
		{
			throw new AssertionError("nothing is created here: " + file);
		}
	}
}
