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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.List;
import java.util.Optional;

import io.github.astrapi69.mystic.crypt.gnupg.GnuPgHome;
import io.github.astrapi69.mystic.crypt.gnupg.KeyRingState;
import io.github.astrapi69.mystic.crypt.plugin.releasekey.GnuPgProgram.ImportAnswer;

/**
 * An empty GnuPG home gpg takes a file of keys into, to see what it makes of it. It is readable for
 * its owner alone, and it is deleted again with everything gpg wrote into it
 */
final class TrialHome implements AutoCloseable
{

	private final Path directory;

	private final GnuPgProgram gnuPg;

	private TrialHome(final Path directory, final GnuPgProgram gnuPg)
	{
		this.directory = directory;
		this.gnuPg = gnuPg;
	}

	/**
	 * Makes an empty home
	 *
	 * @param gnuPg
	 *            the gpg of this computer
	 * @return the home
	 * @throws IOException
	 *             if it cannot be made
	 */
	static TrialHome create(final GnuPgProgram gnuPg) throws IOException
	{
		return new TrialHome(Files.createTempDirectory("release-key-trial-"), gnuPg);
	}

	/**
	 * Lets gpg import a file into this home
	 *
	 * @param file
	 *            the file with the keys
	 * @return what gpg said, or empty when there is no gpg on this computer
	 * @throws IOException
	 *             if gpg does not end or its answer cannot be read
	 */
	Optional<ImportAnswer> importKeys(final Path file) throws IOException
	{
		return gnuPg.importInto(directory, file);
	}

	/**
	 * The keys gpg took
	 *
	 * @return the certificates of this home
	 * @throws IOException
	 *             if the home cannot be read
	 */
	List<KeyRingState> keys() throws IOException
	{
		return GnuPgHome.read(directory);
	}

	@Override
	public void close() throws IOException
	{
		try
		{
			gnuPg.stopTheAgentOf(directory);
		}
		finally
		{
			delete(directory);
		}
	}

	/** Deletes the home with what is in it; the agent removes its sockets itself meanwhile */
	private static void delete(final Path home) throws IOException
	{
		Files.walkFileTree(home, new SimpleFileVisitor<Path>()
		{

			@Override
			public FileVisitResult visitFile(final Path file, final BasicFileAttributes attributes)
				throws IOException
			{
				Files.deleteIfExists(file);
				return FileVisitResult.CONTINUE;
			}

			@Override
			public FileVisitResult visitFileFailed(final Path file, final IOException failure)
				throws IOException
			{
				if (failure instanceof NoSuchFileException)
				{
					return FileVisitResult.CONTINUE;
				}
				throw failure;
			}

			@Override
			public FileVisitResult postVisitDirectory(final Path directory,
				final IOException failure) throws IOException
			{
				Files.delete(directory);
				return FileVisitResult.CONTINUE;
			}
		});
	}
}
