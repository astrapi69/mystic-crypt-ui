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

/**
 * What a copy of secret keys is for
 */
public enum CopyPurpose
{

	/** The backup of the release key, on two media that are kept in different places */
	OFFLINE_MEDIA,

	/** The one key a build server signs with, which never gets the primary key */
	BUILD_SERVER,

	/** The subkeys this computer works with, while the primary key stays offline */
	THIS_COMPUTER;

	/**
	 * The line the purpose is chosen by
	 *
	 * @return the text
	 */
	String label()
	{
		return switch (this)
		{
			case OFFLINE_MEDIA -> ReleaseKeyMessages.getString("releasekey.copy.purpose.offline",
				"Offline media: the chosen keys, on two media");
			case BUILD_SERVER -> ReleaseKeyMessages.getString("releasekey.copy.purpose.server",
				"Build server: one signing subkey alone");
			case THIS_COMPUTER -> ReleaseKeyMessages.getString("releasekey.copy.purpose.computer",
				"This computer: the subkeys, without the primary key");
		};
	}
}
