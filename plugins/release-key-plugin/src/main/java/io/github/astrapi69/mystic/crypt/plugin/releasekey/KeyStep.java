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

import java.util.function.Function;

import javax.swing.JPanel;

import io.github.astrapi69.mystic.crypt.plugin.api.HostWindow;

/**
 * One step with a release key: what to do, why and what to look out for, and the window it is done
 * in. {@link KeyOccasion} says which steps are taken in which order
 */
enum KeyStep
{

	/** Prepares for the day the key is lost */
	CERTIFICATE(ReleaseKeyTool.CERTIFICATE,
		ReleaseKeyMessages.getString("releasekey.steps.certificate",
			"Make a revocation certificate, unless you have one"),
		ReleaseKeyMessages.getString("releasekey.steps.certificate.why",
			"Once for a release key: with this file you can revoke the key even after you lost it or "
				+ "its passphrase. Keep it apart from the key, on paper or in a third place.")),

	/** Makes the subkey that signs from now on */
	SUBKEY(ReleaseKeyTool.SUBKEY,
		ReleaseKeyMessages.getString("releasekey.steps.subkey", "Make the new signing subkey"),
		ReleaseKeyMessages.getString("releasekey.steps.subkey.why",
			"The primary key comes from an offline medium, and the file with the new subkey stays on "
				+ "it.")),

	/** Lets the subkey that signs go on */
	EXTEND(ReleaseKeyTool.EXTEND,
		ReleaseKeyMessages.getString("releasekey.steps.extend", "Give the subkey a later expiry"),
		ReleaseKeyMessages.getString("releasekey.steps.extend.why",
			"The primary key comes from an offline medium. The subkey stays the same key, so a build "
				+ "server that signs with it needs nothing new. Do not extend a subkey somebody else "
				+ "may have.")),

	/** Lets gpg know what the step before made */
	IMPORT(ReleaseKeyTool.IMPORT,
		ReleaseKeyMessages.getString("releasekey.steps.import",
			"Import the file of the step before into GnuPG"),
		ReleaseKeyMessages.getString("releasekey.steps.import.why",
			"Until then this computer knows nothing of the step before, and the steps below work with "
				+ "what your GnuPG home knows. The window shows what the file brings before gpg gets "
				+ "it.")),

	/** Lets everybody else know it */
	PUBLISH(ReleaseKeyTool.PUBLISH,
		ReleaseKeyMessages.getString("releasekey.steps.publish", "Publish the public key"),
		ReleaseKeyMessages.getString("releasekey.steps.publish.why",
			"Everybody checks a signature with the public key from a key server. So sign nothing with "
				+ "a new subkey before the key servers hand it out.")),

	/** Brings both offline media up to date */
	COPY_OFFLINE(ReleaseKeyTool.COPY, hostWindow -> new KeyCopyPanel(CopyPurpose.OFFLINE_MEDIA),
		ReleaseKeyMessages.getString("releasekey.steps.offline",
			"Copy the secret keys onto both offline media"),
		ReleaseKeyMessages.getString("releasekey.steps.offline.why",
			"Either medium alone has to be enough one day. After a new subkey, the file with the keys "
				+ "is the one that was made for it; after a later expiry, it is the copy you have, and "
				+ "the new copy names the new day.")),

	/** Gives a build server the subkey it signs with */
	BUILD_SERVER(ReleaseKeyTool.COPY, hostWindow -> new KeyCopyPanel(CopyPurpose.BUILD_SERVER),
		ReleaseKeyMessages.getString("releasekey.steps.server",
			"Copy the new subkey for the build server, if one signs"),
		ReleaseKeyMessages.getString("releasekey.steps.server.why",
			"The subkey alone, under a passphrase of its own: a build server never gets the primary "
				+ "key. Set the file, that passphrase and the id of the subkey as its secrets, and "
				+ "delete the file afterwards.")),

	/** Ends the time of the subkey that signed so far */
	REVOKE(ReleaseKeyTool.REVOKE,
		ReleaseKeyMessages.getString("releasekey.steps.revoke",
			"Revoke the subkey that was replaced, if there is one"),
		ReleaseKeyMessages.getString("releasekey.steps.revoke.why",
			"Only once every place that signs uses the new subkey and a release signed with it was "
				+ "accepted. What the old one signed before still counts. Without an old one, the two "
				+ "steps below fall away too.")),

	/** Ends the time of a subkey somebody else may have */
	REVOKE_AT_ONCE(ReleaseKeyTool.REVOKE,
		hostWindow -> new RevokeSubkeyPanel(RevocationReason.IN_OTHER_HANDS),
		ReleaseKeyMessages.getString("releasekey.steps.revoke.at.once",
			"Revoke the subkey somebody else has or may have"),
		ReleaseKeyMessages.getString("releasekey.steps.revoke.at.once.why",
			"First of all: until the key servers say so, what somebody else signs with it counts. The "
				+ "primary key comes from an offline medium. Take the subkey off every build server "
				+ "too. If somebody may have the primary key as well, this is not enough: then the "
				+ "whole key has to go, with its revocation certificate and gpg --import.")),

	/** Gives the files people still download a signature that counts */
	SIGN_AGAIN(ReleaseKeyTool.SIGN,
		ReleaseKeyMessages.getString("releasekey.steps.sign.again",
			"Sign again what still has to count"),
		ReleaseKeyMessages.getString("releasekey.steps.sign.again.why",
			"Nothing the old subkey ever signed counts any more. Make sure first that the files are "
				+ "still the ones you made, then sign them with the new subkey and publish the new "
				+ "signatures beside them.")),

	/** Looks whether the media hold what they should, and what is left on this computer */
	CHECK_THE_MEDIA(ReleaseKeyTool.MEDIA,
		ReleaseKeyMessages.getString("releasekey.steps.media",
			"Look at both media once more, and lock them away"),
		ReleaseKeyMessages.getString("releasekey.steps.media.why",
			"The window says what a medium holds. It also names the working folders of these steps "
				+ "that are still on this computer: delete them."));

	private final ReleaseKeyTool tool;

	private final Function<HostWindow, JPanel> window;

	private final String text;

	private final String why;

	KeyStep(final ReleaseKeyTool tool, final String text, final String why)
	{
		this(tool, tool::window, text, why);
	}

	KeyStep(final ReleaseKeyTool tool, final Function<HostWindow, JPanel> window, final String text,
		final String why)
	{
		this.tool = tool;
		this.window = window;
		this.text = text;
		this.why = why;
	}

	/**
	 * What to do
	 *
	 * @return the step in one line
	 */
	String text()
	{
		return text;
	}

	/**
	 * Why, and what to look out for
	 *
	 * @return the explanation
	 */
	String why()
	{
		return why;
	}

	/**
	 * Where it is done
	 *
	 * @return the title of the window
	 */
	String title()
	{
		return tool.title();
	}

	/**
	 * Opens the window the step is done in, set to what the step is for
	 *
	 * @param hostWindow
	 *            where it is opened
	 */
	void openOn(final HostWindow hostWindow)
	{
		hostWindow.openTool(title(), window.apply(hostWindow));
	}
}
