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
import java.util.Set;

/**
 * What the window that revokes a subkey holds. The passphrase is no part of it: it is asked for at
 * the click and goes straight to the process that revokes the subkey
 */
public class RevokeSubkeyPanelModel extends PrimaryKeyChoiceModel
{

	/** The subkeys of the chosen release key */
	private SigningSubkeys subkeys = new SigningSubkeys(List.of(), Set.of(), "");

	/** Why the subkey is revoked */
	private RevocationReason reason = RevocationReason.REPLACED;

	/** The subkey to revoke, null when none is chosen */
	private SigningKey subkey;

	/** The new file for the public key with the revocation, as proposed, typed or chosen */
	private String revokedFile = "";

	/** What the last attempt gave, nothing before the first one */
	private KeyReport report = new KeyReport(false, "", "");

	/**
	 * Gets the subkeys of the chosen release key
	 *
	 * @return the subkeys of the chosen release key
	 */
	public SigningSubkeys getSubkeys()
	{
		return subkeys;
	}

	/**
	 * Sets the subkeys of the chosen release key
	 *
	 * @param subkeys
	 *            the subkeys of the chosen release key
	 */
	public void setSubkeys(final SigningSubkeys subkeys)
	{
		this.subkeys = subkeys;
	}

	/**
	 * Gets why the subkey is revoked
	 *
	 * @return why the subkey is revoked
	 */
	public RevocationReason getReason()
	{
		return reason;
	}

	/**
	 * Sets why the subkey is revoked
	 *
	 * @param reason
	 *            why the subkey is revoked
	 */
	public void setReason(final RevocationReason reason)
	{
		this.reason = reason;
	}

	/**
	 * Gets the subkey to revoke, null when none is chosen
	 *
	 * @return the subkey to revoke, null when none is chosen
	 */
	public SigningKey getSubkey()
	{
		return subkey;
	}

	/**
	 * Sets the subkey to revoke, null when none is chosen
	 *
	 * @param subkey
	 *            the subkey to revoke, null when none is chosen
	 */
	public void setSubkey(final SigningKey subkey)
	{
		this.subkey = subkey;
	}

	/**
	 * Gets the new file for the public key with the revocation, as proposed, typed or chosen
	 *
	 * @return the new file for the public key with the revocation, as proposed, typed or chosen
	 */
	public String getRevokedFile()
	{
		return revokedFile;
	}

	/**
	 * Sets the new file for the public key with the revocation, as proposed, typed or chosen
	 *
	 * @param revokedFile
	 *            the new file for the public key with the revocation, as proposed, typed or chosen
	 */
	public void setRevokedFile(final String revokedFile)
	{
		this.revokedFile = revokedFile;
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
