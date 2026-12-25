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
package io.github.astrapi69.mystic.crypt.signing;

import java.nio.file.Path;
import java.util.Objects;

/**
 * Where the secret key that signs is read from: a GnuPG home or a secret key file, exactly one of
 * the two, as {@code sign-openpgp} takes them
 *
 * @param kind
 *            which of the two
 * @param path
 *            the GnuPG home or the key file
 */
public record KeySource(Kind kind, Path path) {

	/** The two places a secret key is read from, with the option of {@code sign-openpgp} */
	public enum Kind
	{
		/** A GnuPG home, read as gpg keeps it */
		GNUPG_HOME("--gnupg-home"),

		/** A file with the armored secret key, as an offline medium holds it */
		SECRET_KEY_FILE("--secret-key");

		private final String option;

		Kind(final String option)
		{
			this.option = option;
		}

		/**
		 * The option of {@code sign-openpgp} that names this source
		 *
		 * @return the option
		 */
		public String option()
		{
			return option;
		}
	}

	/**
	 * Checks that both parts are given
	 *
	 * @param kind
	 *            which of the two
	 * @param path
	 *            the GnuPG home or the key file
	 */
	public KeySource {
		Objects.requireNonNull(kind, "kind");
		Objects.requireNonNull(path, "path");
	}

	/**
	 * A GnuPG home
	 *
	 * @param directory
	 *            the home
	 * @return the source
	 */
	public static KeySource gnupgHome(final Path directory)
	{
		return new KeySource(Kind.GNUPG_HOME, directory);
	}

	/**
	 * A secret key file
	 *
	 * @param file
	 *            the armored secret key
	 * @return the source
	 */
	public static KeySource secretKeyFile(final Path file)
	{
		return new KeySource(Kind.SECRET_KEY_FILE, file);
	}
}
