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
 * What the window that hands a file to gpg holds
 */
public class GnuPgImportPanelModel
{

	/** The GnuPG home as typed or chosen, blank for the one gpg uses */
	private String gnuPgHomePath = "";

	/** The file with the keys, as typed or chosen */
	private String keyFile = "";

	/** What the last attempt gave, nothing before the first one */
	private KeyReport report = new KeyReport(false, "", "");

	/**
	 * Gets the GnuPG home as typed or chosen, blank for the one gpg uses
	 *
	 * @return the GnuPG home as typed or chosen, blank for the one gpg uses
	 */
	public String getGnuPgHomePath()
	{
		return gnuPgHomePath;
	}

	/**
	 * Sets the GnuPG home as typed or chosen, blank for the one gpg uses
	 *
	 * @param gnuPgHomePath
	 *            the GnuPG home as typed or chosen, blank for the one gpg uses
	 */
	public void setGnuPgHomePath(final String gnuPgHomePath)
	{
		this.gnuPgHomePath = gnuPgHomePath;
	}

	/**
	 * Gets the file with the keys, as typed or chosen
	 *
	 * @return the file with the keys, as typed or chosen
	 */
	public String getKeyFile()
	{
		return keyFile;
	}

	/**
	 * Sets the file with the keys, as typed or chosen
	 *
	 * @param keyFile
	 *            the file with the keys, as typed or chosen
	 */
	public void setKeyFile(final String keyFile)
	{
		this.keyFile = keyFile;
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
