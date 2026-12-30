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
package io.github.astrapi69.mystic.crypt.write;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.security.Security;
import java.util.ArrayList;
import java.util.List;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;

/**
 * Whoever shows the user a failed write is told once, with the file and the reason, and is told
 * nothing when the write worked (#1436). No window is needed for that.
 */
class AFailedWriteIsReportedTest
{

	@TempDir
	File directory;

	private final List<String> notSaved = new ArrayList<>();

	private final List<String> notCreated = new ArrayList<>();

	private final FailedWriteReport report = new FailedWriteReport()
	{
		@Override
		public void databaseNotSaved(final String file, final String reason)
		{
			notSaved.add(file + " | " + reason);
		}

		@Override
		public void databaseNotCreated(final String file, final String reason)
		{
			notCreated.add(file + " | " + reason);
		}
	};

	@BeforeAll
	static void registerBouncyCastle()
	{
		if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null)
		{
			Security.addProvider(new BouncyCastleProvider());
		}
	}

	@Test
	@DisplayName("a save that fails is reported with its file and the reason, and the changes stay unsaved")
	void aFailedSave() throws Exception
	{
		File vault = new File(aFileWhereADirectoryShouldBe(), "vault.mcrdb");
		ApplicationModelBean open = aChangedVault(vault);

		boolean written = GuardedSave.writeOrTell(open, report);

		assertFalse(written);
		assertEquals(1, notSaved.size());
		assertTrue(notSaved.get(0).startsWith(vault.getAbsolutePath() + " | "), notSaved.get(0));
		assertTrue(notSaved.get(0).length() > (vault.getAbsolutePath() + " | ").length(),
			"a reason is named: " + notSaved.get(0));
		assertEquals(List.of(), notCreated);
		assertTrue(open.isDirty());
	}

	@Test
	@DisplayName("a save that works is written and reports nothing")
	void aSaveThatWorks()
	{
		File vault = new File(directory, "vault.mcrdb");
		ApplicationModelBean open = aChangedVault(vault);

		boolean written = GuardedSave.writeOrTell(open, report);

		assertTrue(written);
		assertTrue(vault.length() > 0);
		assertFalse(open.isDirty());
		assertEquals(List.of(), notSaved);
		assertEquals(List.of(), notCreated);
	}

	@Test
	@DisplayName("a new database that cannot be written is reported with its file and the reason")
	void aFailedCreation()
	{
		File target = new File(directory, "new.mcrdb");
		File goneKeyFile = new File(directory, "gone.pem");
		MasterPwFileModelBean settings = aPasswordFor(target);
		settings.setWithKeyFile(true);
		settings.setKeyFileInfo(FileInfo.toFileInfo(goneKeyFile));
		settings.setSelectedKeyFilePath(goneKeyFile.getAbsolutePath());

		boolean written = GuardedCreate.createOrTell(settings, report);

		assertFalse(written);
		assertEquals(1, notCreated.size());
		assertTrue(notCreated.get(0).startsWith(target.getAbsolutePath() + " | "),
			notCreated.get(0));
		assertTrue(notCreated.get(0).contains(goneKeyFile.getName()), notCreated.get(0));
		assertEquals(List.of(), notSaved);
	}

	@Test
	@DisplayName("a new database that is written reports nothing")
	void aCreationThatWorks()
	{
		File target = new File(directory, "new.mcrdb");

		boolean written = GuardedCreate.createOrTell(aPasswordFor(target), report);

		assertTrue(written);
		assertTrue(target.length() > 0);
		assertEquals(List.of(), notSaved);
		assertEquals(List.of(), notCreated);
	}

	private File aFileWhereADirectoryShouldBe() throws Exception
	{
		File notADirectory = new File(directory, "not-a-directory");
		Files.writeString(notADirectory.toPath(), "a file, so nothing can be written beneath it");
		return notADirectory;
	}

	private static ApplicationModelBean aChangedVault(final File vault)
	{
		ApplicationModelBean open = ApplicationModelBean.builder().build();
		open.setMasterPwFileModelBean(aPasswordFor(vault));
		open.setDirty(true);
		return open;
	}

	private static MasterPwFileModelBean aPasswordFor(final File file)
	{
		return MasterPwFileModelBean.builder().applicationFileInfo(FileInfo.toFileInfo(file))
			.selectedApplicationFilePath(file.getAbsolutePath())
			.masterPw(TestPasswords.throwaway().toCharArray()).withMasterPw(true).withKeyFile(false)
			.minPasswordLength(6).build();
	}
}
