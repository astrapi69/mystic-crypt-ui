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

import java.util.List;

/**
 * What the steps with a release key are taken for, and with it which ones are taken in which order.
 * The order keeps every signature that counts checkable: gpg learns first what was made, everybody
 * else before anything is signed with it, and a subkey that was replaced is revoked last. One
 * somebody else may have is revoked first, since until then what they sign with it counts
 */
public enum KeyOccasion
{

	/** The subkey that signs goes on */
	LATER_EXPIRY(
		ReleaseKeyMessages.getString("releasekey.steps.occasion.expiry",
			"The signing subkey expires soon and goes on"),
		KeyStep.EXTEND, KeyStep.IMPORT, KeyStep.PUBLISH, KeyStep.COPY_OFFLINE,
		KeyStep.CHECK_THE_MEDIA),

	/** A new subkey signs, the first one or in place of another */
	NEW_SUBKEY(
		ReleaseKeyMessages.getString("releasekey.steps.occasion.subkey",
			"A new signing subkey, the first one or in place of another"),
		KeyStep.CERTIFICATE, KeyStep.SUBKEY, KeyStep.IMPORT, KeyStep.PUBLISH, KeyStep.COPY_OFFLINE,
		KeyStep.BUILD_SERVER, KeyStep.REVOKE, KeyStep.IMPORT, KeyStep.PUBLISH,
		KeyStep.CHECK_THE_MEDIA),

	/** The subkey that signs has to go at once, and with it everything it signed */
	IN_OTHER_HANDS(
		ReleaseKeyMessages.getString("releasekey.steps.occasion.other.hands",
			"Somebody else has the signing subkey or may have it"),
		KeyStep.REVOKE_AT_ONCE, KeyStep.IMPORT, KeyStep.PUBLISH, KeyStep.SUBKEY, KeyStep.IMPORT,
		KeyStep.PUBLISH, KeyStep.COPY_OFFLINE, KeyStep.BUILD_SERVER, KeyStep.SIGN_AGAIN,
		KeyStep.CHECK_THE_MEDIA);

	private final String label;

	private final List<KeyStep> steps;

	KeyOccasion(final String label, final KeyStep... steps)
	{
		this.label = label;
		this.steps = List.of(steps);
	}

	/**
	 * The steps
	 *
	 * @return the steps in their order
	 */
	List<KeyStep> steps()
	{
		return steps;
	}

	/**
	 * The line the occasion is chosen by. The list compares it with a character typed in it, so the
	 * character chooses the occasion that begins with it
	 *
	 * @return the line
	 */
	@Override
	public String toString()
	{
		return label;
	}
}
