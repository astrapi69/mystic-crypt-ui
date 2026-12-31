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
 * Which release key a window works on, and the file with the secret part of its primary key
 */
public class PrimaryKeyChoiceModel
{

	/** The GnuPG home as typed or chosen, blank for the one gpg uses */
	private String gnuPgHomePath = "";

	/** The primary keys the last reading of the home gave */
	private PrimaryKeys primaryKeys = new PrimaryKeys(List.of(), null, "");

	/** The primary key that is worked with, null when none is chosen */
	private SigningKey primaryKey;

	/** The file with the secret part of the primary key, as typed or chosen */
	private String primaryKeyFile = "";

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
	 * Gets the primary keys the last reading of the home gave
	 *
	 * @return the primary keys the last reading of the home gave
	 */
	public PrimaryKeys getPrimaryKeys()
	{
		return primaryKeys;
	}

	/**
	 * Sets the primary keys the last reading of the home gave
	 *
	 * @param primaryKeys
	 *            the primary keys the last reading of the home gave
	 */
	public void setPrimaryKeys(final PrimaryKeys primaryKeys)
	{
		this.primaryKeys = primaryKeys;
	}

	/**
	 * Gets the primary key that is worked with, null when none is chosen
	 *
	 * @return the primary key that is worked with, null when none is chosen
	 */
	public SigningKey getPrimaryKey()
	{
		return primaryKey;
	}

	/**
	 * Sets the primary key that is worked with, null when none is chosen
	 *
	 * @param primaryKey
	 *            the primary key that is worked with, null when none is chosen
	 */
	public void setPrimaryKey(final SigningKey primaryKey)
	{
		this.primaryKey = primaryKey;
	}

	/**
	 * Gets the file with the secret part of the primary key, as typed or chosen
	 *
	 * @return the file with the secret part of the primary key, as typed or chosen
	 */
	public String getPrimaryKeyFile()
	{
		return primaryKeyFile;
	}

	/**
	 * Sets the file with the secret part of the primary key, as typed or chosen
	 *
	 * @param primaryKeyFile
	 *            the file with the secret part of the primary key, as typed or chosen
	 */
	public void setPrimaryKeyFile(final String primaryKeyFile)
	{
		this.primaryKeyFile = primaryKeyFile;
	}
}
