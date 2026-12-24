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
package io.github.astrapi69.mystic.crypt;

import java.util.UUID;

/**
 * Throwaway credentials for tests.
 * <p>
 * A test that needs a password almost always builds the thing that password protects: a database in
 * a temporary directory, a key store, an encrypted file. Such a password guards nothing beyond the
 * test run, and writing one into the source makes it look exactly like a credential that does guard
 * something - to a reader, and to the secret scanner that reads every pull request.
 * <p>
 * So they are made up per run. The one exception is the password of a fixture that is checked in
 * and therefore cannot change; it lives here, in one place, with its reason next to it.
 */
public final class TestPasswords
{

	/**
	 * The password of the checked-in KeePass fixtures {@code src/test/resources/test-db.kdbx} and,
	 * in {@code src/e2eKdbx/resources/kdbx}, {@code keepass2-kdbx31-protected-attachment.kdbx} and
	 * {@code keepassxc-2.7.10-kdbx4-saved-from-kdbx31-protected-attachment.kdbx} (each checked with
	 * {@code keepassxc-cli ls}).
	 * <p>
	 * This one cannot be made up: the file it opens is in the repository and was encrypted with it.
	 * It protects a database of invented entries and guards nothing else.
	 */
	public static final String KEEPASS_FIXTURE = "foo-secret-bar-1969-?";

	/**
	 * The password of three checked-in KeePassXC fixtures in {@code src/e2eKdbx/resources/kdbx}:
	 * {@code keepassxc-2.7.10-kdbx4.kdbx}, {@code keepassxc-2.7.10-kdbx31-three-entries.kdbx} and
	 * {@code keepassxc-2.7.10-kdbx31-history-attachment.kdbx} (each checked with
	 * {@code keepassxc-cli ls}). The two protected-attachment fixtures there take
	 * {@link #KEEPASS_FIXTURE}.
	 * <p>
	 * It cannot be made up either: KeePassXC wrote the files with it (README beside the fixtures).
	 * They hold invented entries and guard nothing else.
	 */
	public static final String KEEPASSXC_FIXTURE = "fixture";

	/**
	 * The password of the checked-in vaults of 7.2 and 7.3 in
	 * {@code src/testSupport/resources/compat/vaults} (#624).
	 * <p>
	 * It cannot be made up either: those releases wrote the files with it, through their own save
	 * path ({@code scripts/fixtures/write-vaults-of-7x.sh}). They hold invented entries and guard
	 * nothing else.
	 */
	public static final String VAULTS_OF_7X_FIXTURE = "written-by-seven-x-for-624";

	/**
	 * The password of the checked-in vault that 8 wrote with a password and a key file together,
	 * {@code vault-8-password-and-key-file.mcrdb} in
	 * {@code src/testSupport/resources/compat/vaults} (#650).
	 * <p>
	 * It cannot be made up either: 8 wrote the file with it, through its own save path for both
	 * ({@code scripts/fixtures/WriteWithAnOldRelease.java}). The vault holds invented entries and
	 * guards nothing else.
	 */
	public static final String VAULT_OF_8_FIXTURE = "written-by-eight-for-650";

	/**
	 * The password of the checked-in vault the published 8.14 wrote through its password save path,
	 * {@code vault-8.14.mcrdb} in {@code src/testSupport/resources/compat/vaults} (#864).
	 * <p>
	 * It cannot be made up either: 8.14 wrote the file with it
	 * ({@code scripts/fixtures/WriteWithAnOldRelease.java}). The vault holds invented entries and
	 * guards nothing else; it pins that an entry property, a {@code KeyValuePair} in the stored
	 * XML, reads the same across silly-bean versions.
	 */
	public static final String VAULT_OF_8_14_FIXTURE = "written-by-eight-fourteen-for-864";

	/**
	 * The password of the checked-in vaults of 7.2, 7.3, 8 and 8.1.1 that carry a password and that
	 * #624 and #650 did not write, in {@code src/testSupport/resources/compat/vaults} (#864): 7.2
	 * and 7.3 with a password and a key file, 8 with a password, 8.1.1 with a password and with a
	 * password and a key file.
	 * <p>
	 * It cannot be made up either: those releases wrote the files with it, through their own save
	 * paths ({@code scripts/fixtures/write-vaults-of-every-variant.sh}, run in GitHub Actions).
	 * They hold invented entries and guard nothing else.
	 */
	public static final String VAULTS_OF_EVERY_VARIANT_FIXTURE = "written-by-each-release-for-864";

	/**
	 * The passphrase of the checked-in file and text the file encryption window wrote,
	 * {@code src/test/resources/compat/file-crypt} (#877).
	 * <p>
	 * It cannot be made up either: the window sealed them with it
	 * ({@code scripts/fixtures/write-file-crypt-formats.sh window}). They hold invented text and
	 * guard nothing else.
	 */
	public static final String FILE_CRYPT_WINDOW_FIXTURE = "sealed-by-the-window-for-877";

	private TestPasswords()
	{
	}

	/**
	 * A password for something the test itself creates, different on every run
	 *
	 * @return the password
	 */
	public static String throwaway()
	{
		return "throwaway-" + UUID.randomUUID();
	}

	/**
	 * The same as {@link #throwaway()}, for the interfaces that take a character array
	 *
	 * @return the password
	 */
	public static char[] throwawayChars()
	{
		return throwaway().toCharArray();
	}
}
