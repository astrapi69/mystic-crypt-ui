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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.file.create.model.FileInfo;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.signin.MasterPwFileModelBean;
import io.github.astrapi69.mystic.crypt.provider.SecurityProviderSupport;

/**
 * The file of the open vault changes with a "Save As" that wrote the chosen file, and with no other
 */
class SaveAsChangesTheFileOnlyWhenItIsWrittenTest
{

	private static final byte[] SOMEBODY_ELSES = "somebody else's database"
		.getBytes(StandardCharsets.UTF_8);

	@TempDir
	private File directory;

	private File opened;

	private File chosen;

	private ApplicationModelBean vault;

	/** The file of the vault at the moment the user is told, and what the user is told */
	private final List<String> told = new ArrayList<>();

	private final FailedWriteReport report = new FailedWriteReport()
	{
		@Override
		public void databaseNotSaved(final String file, final String reason)
		{
			told.add(new File(file).getName() + " was not written, the file of the vault is "
				+ fileOfTheVault().getName());
		}

		@Override
		public void databaseNotCreated(final String file, final String reason)
		{
			throw new AssertionError("nothing is created here: " + file);
		}
	};

	@BeforeAll
	static void registerBouncyCastle()
	{
		SecurityProviderSupport.ensureBouncyCastle();
	}

	@BeforeEach
	void openAVault()
	{
		opened = new File(directory, "opened.mcrdb");
		chosen = new File(directory, "chosen.mcrdb");
		vault = ApplicationModelBean.builder().build();
		vault.setMasterPwFileModelBean(
			MasterPwFileModelBean.builder().applicationFileInfo(FileInfo.toFileInfo(opened))
				.masterPw(TestPasswords.throwawayChars()).withMasterPw(true).build());
		assertTrue(GuardedSave.writeOrTell(vault, report));
		vault.setDirty(true);
	}

	@Test
	void aSaveAsThatIsWritten_makesTheChosenFileTheFileOfTheVault() throws Exception
	{
		byte[] before = Files.readAllBytes(opened.toPath());

		assertTrue(GuardedSave.writeToOrTell(vault, chosen, report));

		assertEquals(chosen, fileOfTheVault());
		assertTrue(chosen.length() > 0);
		assertFalse(vault.isDirty());
		assertArrayEquals(before, Files.readAllBytes(opened.toPath()));
		assertEquals(List.of(), told);
	}

	@Test
	void aSaveAsThatFails_leavesTheFileOfTheVault_beforeTheUserIsTold() throws Exception
	{
		nothingCanBeWrittenToTheChosenFile();

		assertFalse(GuardedSave.writeToOrTell(vault, chosen, report));

		assertEquals(List.of("chosen.mcrdb was not written, the file of the vault is opened.mcrdb"),
			told);
		assertEquals(opened, fileOfTheVault());
		assertTrue(vault.isDirty());
		assertFalse(chosen.exists(), "no empty file is left behind");
	}

	@Test
	void aSaveAsThatFails_leavesTheDatabaseItWasToReplace() throws Exception
	{
		Files.write(chosen.toPath(), SOMEBODY_ELSES);
		nothingCanBeWrittenToTheChosenFile();

		assertFalse(GuardedSave.writeToOrTell(vault, chosen, report));

		assertArrayEquals(SOMEBODY_ELSES, Files.readAllBytes(chosen.toPath()));
		assertEquals(opened, fileOfTheVault());
	}

	/** A directory with something in it stands where the new content is written first */
	private void nothingCanBeWrittenToTheChosenFile() throws Exception
	{
		File inTheWay = new File(directory, chosen.getName() + ".part");
		assertTrue(inTheWay.mkdir());
		Files.writeString(new File(inTheWay, "occupied").toPath(), "so that nobody removes it");
	}

	private File fileOfTheVault()
	{
		return vault.getMasterPwFileModelBean().getApplicationFileInfo().toFile();
	}
}
