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
package io.github.astrapi69.mystic.crypt.plugin.releasekey;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

/**
 * The folders the release-key steps work in on the machine, in the user's home: the offline copies
 * before they go onto the media, the CI copy of the signing subkey, and the keyring of step 9. They
 * hold secret key material, protected by passphrases only, and step 9 removes them once the primary
 * key is offline; one that is still there is a copy nobody meant to keep.
 */
final class WorkingCopies
{

	/** The working folder the copy for a build server is made in */
	static final String BUILD_SERVER_FOLDER = "release-key-ci";

	/** The working folder of step 9, which the copy for this computer is made in */
	static final String THIS_COMPUTER_FOLDER = "release-key-step9";

	/** The names of the working folders, in the order the release-key steps make them */
	static final List<String> FOLDER_NAMES = List.of("release-key-offline", BUILD_SERVER_FOLDER,
		THIS_COMPUTER_FOLDER);

	private WorkingCopies()
	{
	}

	/**
	 * Finds the working folders that are there
	 *
	 * @param userHome
	 *            the home of the user
	 * @return the working folders in that home, in the order of {@link #FOLDER_NAMES}
	 */
	static List<Path> in(final Path userHome)
	{
		return FOLDER_NAMES.stream().map(userHome::resolve).filter(Files::isDirectory).toList();
	}

	/**
	 * The line that says what {@link #in(Path)} found
	 *
	 * @param present
	 *            the working folders that are there
	 * @param userHome
	 *            the home they were looked for in
	 * @return the folders step 9 still has to remove, or that the home holds none
	 */
	static String describe(final List<Path> present, final Path userHome)
	{
		if (present.isEmpty())
		{
			return String.format(ReleaseKeyMessages.getString("releasekey.medium.working.none",
				"No working folder of the release-key steps is in %s"), userHome);
		}
		return String.format(
			ReleaseKeyMessages.getString("releasekey.medium.working.present",
				"Still on this machine, for step 9 of the release-key steps to remove: %s"),
			present.stream().map(Path::toString).collect(Collectors.joining(", ")));
	}
}
