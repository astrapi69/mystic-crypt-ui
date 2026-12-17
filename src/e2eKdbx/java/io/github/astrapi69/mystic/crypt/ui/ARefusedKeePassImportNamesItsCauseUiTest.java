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
package io.github.astrapi69.mystic.crypt.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.text.MessageFormat;
import java.util.Arrays;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.Messages;
import io.github.astrapi69.mystic.crypt.MysticCryptApplicationFrame;
import io.github.astrapi69.mystic.crypt.TestPasswords;

/**
 * A refused KeePass import tells which cause refused it, through the running application: a wrong
 * password says so, and a file that names a key derivation function this version cannot read names
 * it and the way out
 */
class ARefusedKeePassImportNamesItsCauseUiTest extends AbstractUiTest
{

	private static final String MASTER_PASSWORD = TestPasswords.throwaway();

	/**
	 * Written by KeePassXC 2.7.10 with Argon2d, opened with {@link TestPasswords#KEEPASSXC_FIXTURE}
	 */
	private static final String FIXTURE = "keepassxc-2.7.10-kdbx4.kdbx";

	private static final UUID ARGON2D = UUID.fromString("EF636DDF-8C29-444B-91F7-A9A403E30A0C");

	private static final UUID ARGON2ID = UUID.fromString("9E298B19-56DB-4773-B23D-FC3EC6F0A1E6");

	@Test
	@DisplayName("a wrong password shows that the password or the key file is wrong, and adds nothing")
	void aWrongPassword_showsTheCredentialsMessage() throws Exception
	{
		ApplicationSteps application = signedInWithAnEmptyVault("wrong-password.mcrdb");
		int before = application.treeNodeCount();

		String refusal = application.importKeePassDatabaseReadingTheRefusal(
			KdbxFixtures.copy(FIXTURE, tempHome), TestPasswords.throwaway());

		assertEquals(Messages.getString("keepass.import.failed.credentials", ""), refusal);
		assertEquals(before, application.treeNodeCount(), "a refused import adds no group");
		assertFalse(MysticCryptApplicationFrame.getInstance().getModelObject().isDirty());
	}

	@Test
	@DisplayName("a file that names Argon2id names it, and the way out of Argon2d")
	void aFileWithArgon2id_namesItAndTheWayOut() throws Exception
	{
		ApplicationSteps application = signedInWithAnEmptyVault("argon2id.mcrdb");
		File file = KdbxFixtures.copy(FIXTURE, tempHome);
		byte[] bytes = Files.readAllBytes(file.toPath());
		int at = indexOf(bytes, bytesOf(ARGON2D));
		assertTrue(at >= 0, "the fixture names Argon2d in its outer header");
		System.arraycopy(bytesOf(ARGON2ID), 0, bytes, at, 16);
		Files.write(file.toPath(), bytes);

		String refusal = application.importKeePassDatabaseReadingTheRefusal(file,
			TestPasswords.KEEPASSXC_FIXTURE);

		assertEquals(MessageFormat.format(
			Messages.getString("keepass.import.failed.unsupported.kdf", ""), "Argon2id"), refusal);
		assertTrue(refusal.contains("Argon2id") && refusal.contains("Argon2d"), refusal);
	}

	private ApplicationSteps signedInWithAnEmptyVault(final String name) throws Exception
	{
		File vault = new File(tempHome, name);
		createDatabaseFileHeadless(vault, MASTER_PASSWORD);
		return signInWithExistingDatabase(vault, MASTER_PASSWORD);
	}

	private static byte[] bytesOf(final UUID uuid)
	{
		return ByteBuffer.allocate(16).putLong(uuid.getMostSignificantBits())
			.putLong(uuid.getLeastSignificantBits()).array();
	}

	private static int indexOf(final byte[] bytes, final byte[] pattern)
	{
		for (int start = 0; start <= bytes.length - pattern.length; start++)
		{
			if (Arrays.equals(bytes, start, start + pattern.length, pattern, 0, pattern.length))
			{
				return start;
			}
		}
		return -1;
	}
}
