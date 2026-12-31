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

import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest.Algorithm;

/**
 * What the window that makes a signing subkey holds. The passphrase is no part of it: it is asked
 * for at the click and goes straight to the process that makes the subkey
 */
public class NewSubkeyPanelModel extends PrimaryKeyChoiceModel
{

	/** The algorithm of the subkey */
	private Algorithm algorithm = Algorithm.RSA4096;

	/** The day the subkey expires, as typed */
	private String expires = "";

	/** The new file for the subkey, as proposed, typed or chosen */
	private String subkeyFile = "";

	/** What the last attempt gave, nothing before the first one */
	private KeyReport report = new KeyReport(false, "", "");

	/**
	 * Gets the algorithm of the subkey
	 *
	 * @return the algorithm of the subkey
	 */
	public Algorithm getAlgorithm()
	{
		return algorithm;
	}

	/**
	 * Sets the algorithm of the subkey
	 *
	 * @param algorithm
	 *            the algorithm of the subkey
	 */
	public void setAlgorithm(final Algorithm algorithm)
	{
		this.algorithm = algorithm;
	}

	/**
	 * Gets the day the subkey expires, as typed
	 *
	 * @return the day the subkey expires, as typed
	 */
	public String getExpires()
	{
		return expires;
	}

	/**
	 * Sets the day the subkey expires, as typed
	 *
	 * @param expires
	 *            the day the subkey expires, as typed
	 */
	public void setExpires(final String expires)
	{
		this.expires = expires;
	}

	/**
	 * Gets the new file for the subkey, as proposed, typed or chosen
	 *
	 * @return the new file for the subkey, as proposed, typed or chosen
	 */
	public String getSubkeyFile()
	{
		return subkeyFile;
	}

	/**
	 * Sets the new file for the subkey, as proposed, typed or chosen
	 *
	 * @param subkeyFile
	 *            the new file for the subkey, as proposed, typed or chosen
	 */
	public void setSubkeyFile(final String subkeyFile)
	{
		this.subkeyFile = subkeyFile;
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
