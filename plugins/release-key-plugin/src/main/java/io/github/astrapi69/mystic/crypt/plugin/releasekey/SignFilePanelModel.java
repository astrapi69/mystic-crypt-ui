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
 * Everything the {@link SignFilePanel} holds: the file to sign, the GnuPG home as typed, its
 * signing keys of the last reading and the one chosen, where the signature goes, and what the last
 * attempt gave. The passphrase is not part of it: it is asked for at the click and overwritten by
 * the signing.
 */
public class SignFilePanelModel
{

	/** The file to sign, as typed or chosen */
	private String file = "";

	/** Where the signature goes, empty as long as no file is named */
	private String signature = "";

	/** The GnuPG home as typed or chosen, blank for the one gpg uses */
	private String gnuPgHomePath = "";

	/** The signing keys the last reading of the home gave */
	private SigningKeys signingKeys = new SigningKeys(List.of(), "");

	/** The key that signs, null when none is chosen */
	private SigningKey chosenKey;

	/** What the last attempt gave, nothing before the first one */
	private SigningReport report = new SigningReport(false, "", "");

	/**
	 * Gets the file to sign, as typed or chosen
	 *
	 * @return the file to sign, as typed or chosen
	 */
	public String getFile()
	{
		return file;
	}

	/**
	 * Sets the file to sign, as typed or chosen
	 *
	 * @param file
	 *            the file to sign, as typed or chosen
	 */
	public void setFile(final String file)
	{
		this.file = file;
	}

	/**
	 * Gets where the signature goes, empty as long as no file is named
	 *
	 * @return where the signature goes, empty as long as no file is named
	 */
	public String getSignature()
	{
		return signature;
	}

	/**
	 * Sets where the signature goes, empty as long as no file is named
	 *
	 * @param signature
	 *            where the signature goes, empty as long as no file is named
	 */
	public void setSignature(final String signature)
	{
		this.signature = signature;
	}

	/**
	 * Gets the GnuPG home as typed
	 *
	 * @return the GnuPG home as typed
	 */
	public String getGnuPgHomePath()
	{
		return gnuPgHomePath;
	}

	/**
	 * Sets the GnuPG home as typed
	 *
	 * @param gnuPgHomePath
	 *            the GnuPG home as typed
	 */
	public void setGnuPgHomePath(final String gnuPgHomePath)
	{
		this.gnuPgHomePath = gnuPgHomePath;
	}

	/**
	 * Gets the signing keys the last reading of the home gave
	 *
	 * @return the signing keys the last reading of the home gave
	 */
	public SigningKeys getSigningKeys()
	{
		return signingKeys;
	}

	/**
	 * Sets the signing keys the last reading of the home gave
	 *
	 * @param signingKeys
	 *            the signing keys the last reading of the home gave
	 */
	public void setSigningKeys(final SigningKeys signingKeys)
	{
		this.signingKeys = signingKeys;
	}

	/**
	 * Gets the key that signs, null when none is chosen
	 *
	 * @return the key that signs, null when none is chosen
	 */
	public SigningKey getChosenKey()
	{
		return chosenKey;
	}

	/**
	 * Sets the key that signs, null when none is chosen
	 *
	 * @param chosenKey
	 *            the key that signs, null when none is chosen
	 */
	public void setChosenKey(final SigningKey chosenKey)
	{
		this.chosenKey = chosenKey;
	}

	/**
	 * Gets what the last attempt gave
	 *
	 * @return what the last attempt gave
	 */
	public SigningReport getReport()
	{
		return report;
	}

	/**
	 * Sets what the last attempt gave
	 *
	 * @param report
	 *            what the last attempt gave
	 */
	public void setReport(final SigningReport report)
	{
		this.report = report;
	}
}
