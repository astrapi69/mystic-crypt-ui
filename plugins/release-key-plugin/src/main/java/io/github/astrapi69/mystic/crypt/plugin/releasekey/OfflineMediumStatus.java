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

import java.io.IOException;
import java.nio.file.FileSystemException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;

import io.github.astrapi69.mystic.crypt.gnupg.MediumState;
import io.github.astrapi69.mystic.crypt.gnupg.OfflineMedium;

/**
 * One reading of an offline medium for the view: the keys with a copy in its folder, and a line
 * that says what was read - or why nothing could be, so that an empty table is never mistaken for
 * an empty medium. The reading itself is the library's {@link OfflineMedium}.
 */
final class OfflineMediumStatus
{

	private OfflineMediumStatus()
	{
	}

	/**
	 * Reads the folder of a medium
	 *
	 * @param folderAsTyped
	 *            the folder as typed or chosen; blank reads nothing
	 * @return what to show
	 */
	static MediumReport read(final String folderAsTyped)
	{
		if (folderAsTyped == null || folderAsTyped.isBlank())
		{
			return new MediumReport(List.of(),
				ReleaseKeyMessages.getString("releasekey.medium.result.unnamed",
					"No medium read yet: name the folder of a mounted offline medium"),
				false);
		}
		String typedFolder = folderAsTyped.trim();
		try
		{
			return reportOf(OfflineMedium.read(Path.of(typedFolder)));
		}
		catch (InvalidPathException noPath)
		{
			return unreadable(typedFolder.replace('\0', '?'), noPath.getReason());
		}
		catch (IOException exception)
		{
			return unreadable(typedFolder, reasonOf(exception));
		}
	}

	private static MediumReport reportOf(final MediumState medium)
	{
		String line = medium.ownerTrust()
			? ReleaseKeyMessages.getString("releasekey.medium.result.with.owner.trust",
				"%d key(s) in %s, owner trust present")
			: ReleaseKeyMessages.getString("releasekey.medium.result.without.owner.trust",
				"%d key(s) in %s, owner trust missing");
		return new MediumReport(medium.keys(),
			String.format(line, medium.keys().size(), medium.folder()), false);
	}

	private static MediumReport unreadable(final String typedFolder, final String reason)
	{
		return new MediumReport(List.of(),
			String.format(ReleaseKeyMessages.getString("releasekey.medium.result.unreadable",
				"Could not read the offline medium %s: %s"), typedFolder, reason),
			true);
	}

	/**
	 * Why the folder could not be read. A file system exception's message starts with the path the
	 * line already names, so its reason is taken alone where it has one
	 */
	private static String reasonOf(final IOException exception)
	{
		return exception instanceof FileSystemException fileSystem && fileSystem.getReason() != null
			? fileSystem.getReason()
			: exception.getMessage();
	}
}
