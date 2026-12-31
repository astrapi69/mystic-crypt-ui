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
 * What the window that extends the expiry of a subkey holds. The passphrase is no part of it: it is
 * asked for at the click and goes straight to the process that extends the expiry
 */
public class ExtendSubkeyPanelModel extends PrimaryKeyChoiceModel
{

	/** The subkeys of the chosen release key */
	private ExtendableSubkeys subkeys = new ExtendableSubkeys(List.of(), "");

	/** The subkey that gets a later expiry, null when none is chosen */
	private SigningKey subkey;

	/** The day the subkey expires from now on, as typed */
	private String expires = "";

	/** The new file for the public key with the new expiry, as proposed, typed or chosen */
	private String extendedFile = "";

	/** What the last attempt gave, nothing before the first one */
	private KeyReport report = new KeyReport(false, "", "");

	/**
	 * Gets the subkeys of the chosen release key
	 *
	 * @return the subkeys of the chosen release key
	 */
	public ExtendableSubkeys getSubkeys()
	{
		return subkeys;
	}

	/**
	 * Sets the subkeys of the chosen release key
	 *
	 * @param subkeys
	 *            the subkeys of the chosen release key
	 */
	public void setSubkeys(final ExtendableSubkeys subkeys)
	{
		this.subkeys = subkeys;
	}

	/**
	 * Gets the subkey that gets a later expiry, null when none is chosen
	 *
	 * @return the subkey that gets a later expiry, null when none is chosen
	 */
	public SigningKey getSubkey()
	{
		return subkey;
	}

	/**
	 * Sets the subkey that gets a later expiry, null when none is chosen
	 *
	 * @param subkey
	 *            the subkey that gets a later expiry, null when none is chosen
	 */
	public void setSubkey(final SigningKey subkey)
	{
		this.subkey = subkey;
	}

	/**
	 * Gets the day the subkey expires from now on, as typed
	 *
	 * @return the day the subkey expires from now on, as typed
	 */
	public String getExpires()
	{
		return expires;
	}

	/**
	 * Sets the day the subkey expires from now on, as typed
	 *
	 * @param expires
	 *            the day the subkey expires from now on, as typed
	 */
	public void setExpires(final String expires)
	{
		this.expires = expires;
	}

	/**
	 * Gets the new file for the public key with the new expiry, as proposed, typed or chosen
	 *
	 * @return the new file for the public key with the new expiry, as proposed, typed or chosen
	 */
	public String getExtendedFile()
	{
		return extendedFile;
	}

	/**
	 * Sets the new file for the public key with the new expiry, as proposed, typed or chosen
	 *
	 * @param extendedFile
	 *            the new file for the public key with the new expiry, as proposed, typed or chosen
	 */
	public void setExtendedFile(final String extendedFile)
	{
		this.extendedFile = extendedFile;
	}

	/**
	 * Gets what the last attempt gave, nothing before the first one
	 *
	 * @return what the last attempt gave, nothing before the first one
	 */
	public KeyReport getReport()
	{
		return report;
	}

	/**
	 * Sets what the last attempt gave, nothing before the first one
	 *
	 * @param report
	 *            what the last attempt gave, nothing before the first one
	 */
	public void setReport(final KeyReport report)
	{
		this.report = report;
	}
}
