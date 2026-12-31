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

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * What the window that copies secret keys holds. The passphrases are no part of it: they are asked
 * for at the click and go straight to the process that copies the keys
 */
public class KeyCopyPanelModel
{

	/** The file with the secret keys, as typed or chosen */
	private String secretKeyFile = "";

	/** The file the keys below were read from, as it was typed or chosen then */
	private String readFile = "";

	/** The keys the last reading of the file gave */
	private SecretKeysInFile keys = new SecretKeysInFile(List.of(), "");

	/** The fingerprints of the keys that are copied */
	private Set<String> chosen = new LinkedHashSet<>();

	/** What the copy is for */
	private CopyPurpose purpose = CopyPurpose.OFFLINE_MEDIA;

	/** The new file, as proposed, typed or chosen */
	private String firstCopy = "";

	/** The new file on the second medium, as typed or chosen, blank for none */
	private String secondCopy = "";

	/** What the last attempt gave, nothing before the first one */
	private KeyReport report = new KeyReport(false, "", "");

	/**
	 * Gets the file with the secret keys, as typed or chosen
	 *
	 * @return the file with the secret keys, as typed or chosen
	 */
	public String getSecretKeyFile()
	{
		return secretKeyFile;
	}

	/**
	 * Sets the file with the secret keys, as typed or chosen
	 *
	 * @param secretKeyFile
	 *            the file with the secret keys, as typed or chosen
	 */
	public void setSecretKeyFile(final String secretKeyFile)
	{
		this.secretKeyFile = secretKeyFile;
	}

	/**
	 * Gets the file the keys below were read from, as it was typed or chosen then
	 *
	 * @return the file the keys below were read from, as it was typed or chosen then
	 */
	public String getReadFile()
	{
		return readFile;
	}

	/**
	 * Sets the file the keys below were read from, as it was typed or chosen then
	 *
	 * @param readFile
	 *            the file the keys below were read from, as it was typed or chosen then
	 */
	public void setReadFile(final String readFile)
	{
		this.readFile = readFile;
	}

	/**
	 * Gets the keys the last reading of the file gave
	 *
	 * @return the keys the last reading of the file gave
	 */
	public SecretKeysInFile getKeys()
	{
		return keys;
	}

	/**
	 * Sets the keys the last reading of the file gave
	 *
	 * @param keys
	 *            the keys the last reading of the file gave
	 */
	public void setKeys(final SecretKeysInFile keys)
	{
		this.keys = keys;
	}

	/**
	 * Gets the fingerprints of the keys that are copied
	 *
	 * @return the fingerprints of the keys that are copied
	 */
	public Set<String> getChosen()
	{
		return chosen;
	}

	/**
	 * Sets the fingerprints of the keys that are copied
	 *
	 * @param chosen
	 *            the fingerprints of the keys that are copied
	 */
	public void setChosen(final Set<String> chosen)
	{
		this.chosen = chosen;
	}

	/**
	 * Gets what the copy is for
	 *
	 * @return what the copy is for
	 */
	public CopyPurpose getPurpose()
	{
		return purpose;
	}

	/**
	 * Sets what the copy is for
	 *
	 * @param purpose
	 *            what the copy is for
	 */
	public void setPurpose(final CopyPurpose purpose)
	{
		this.purpose = purpose;
	}

	/**
	 * Gets the new file, as proposed, typed or chosen
	 *
	 * @return the new file, as proposed, typed or chosen
	 */
	public String getFirstCopy()
	{
		return firstCopy;
	}

	/**
	 * Sets the new file, as proposed, typed or chosen
	 *
	 * @param firstCopy
	 *            the new file, as proposed, typed or chosen
	 */
	public void setFirstCopy(final String firstCopy)
	{
		this.firstCopy = firstCopy;
	}

	/**
	 * Gets the new file on the second medium, as typed or chosen, blank for none
	 *
	 * @return the new file on the second medium, as typed or chosen, blank for none
	 */
	public String getSecondCopy()
	{
		return secondCopy;
	}

	/**
	 * Sets the new file on the second medium, as typed or chosen, blank for none
	 *
	 * @param secondCopy
	 *            the new file on the second medium, as typed or chosen, blank for none
	 */
	public void setSecondCopy(final String secondCopy)
	{
		this.secondCopy = secondCopy;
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
