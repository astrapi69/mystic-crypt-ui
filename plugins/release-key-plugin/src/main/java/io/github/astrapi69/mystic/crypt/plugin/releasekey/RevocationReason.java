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

import io.github.astrapi69.mystic.crypt.gnupg.KeyState;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRevocationRequest.Reason;

/**
 * Why a subkey is revoked. It decides what still counts of what the subkey signed, so a wrong one
 * is no matter of wording: one that was only replaced takes every release down with it, and one
 * somebody else has leaves that somebody signatures that count
 */
public enum RevocationReason
{

	/** Another subkey took its place: what it signed before still counts */
	REPLACED(Reason.SUPERSEDED, ReleaseKeyMessages.getString("releasekey.revoke.reason.replaced",
		"It was replaced: what it signed before still counts")),

	/** Somebody else has its secret part or may have it: nothing it ever signed counts any more */
	IN_OTHER_HANDS(Reason.COMPROMISED,
		ReleaseKeyMessages.getString("releasekey.revoke.reason.other.hands",
			"Somebody else has it or may have it: nothing it ever signed counts any more"));

	private final Reason requested;

	private final String label;

	RevocationReason(final Reason requested, final String label)
	{
		this.requested = requested;
		this.label = label;
	}

	/**
	 * What the application is asked for
	 *
	 * @return the reason in the words of the standard
	 */
	Reason requested()
	{
		return requested;
	}

	/**
	 * Whether a subkey can be revoked for this reason. One that was replaced can turn out to be in
	 * other hands later, so it is revoked once more; the other way round a second revocation would
	 * change nothing
	 *
	 * @param subkey
	 *            the subkey
	 * @return whether the revocation would say more than what is known of the subkey
	 */
	boolean saysMoreOf(final KeyState subkey)
	{
		return this == REPLACED ? subkey.revoked() == null : !subkey.revokedForEverythingSigned();
	}

	/**
	 * How many subkeys there are to choose from
	 *
	 * @param count
	 *            their number
	 * @return the line about them
	 */
	String lineAbout(final int count)
	{
		if (count == 0)
		{
			return this == REPLACED
				? ReleaseKeyMessages.getString("releasekey.revoke.subkeys.none",
					"The key has no subkey that signs and is not revoked")
				: ReleaseKeyMessages.getString("releasekey.revoke.subkeys.other.hands.none",
					"The key has no subkey that signs and whose signatures still count");
		}
		return String.format(this == REPLACED
			? ReleaseKeyMessages.getString("releasekey.revoke.subkeys.found",
				"%d subkey(s) that sign and are not revoked")
			: ReleaseKeyMessages.getString("releasekey.revoke.subkeys.other.hands.found",
				"%d subkey(s) that sign and whose signatures still count"),
			count);
	}

	/**
	 * The line the reason is chosen by. The list compares it with a character typed in it, so the
	 * character chooses the reason that begins with it
	 *
	 * @return the line
	 */
	@Override
	public String toString()
	{
		return label;
	}
}
