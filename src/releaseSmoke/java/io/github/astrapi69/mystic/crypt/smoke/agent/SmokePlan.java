/**
 * The MIT License
 *
 * Copyright (C) 2026 Asterios Raptis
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
package io.github.astrapi69.mystic.crypt.smoke.agent;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * What one start of the installed application is to do, written by the test and read by the agent
 * in the application's JVM (#1004). The file is a properties file in UTF-8, named by the system
 * property {@value #PROPERTY}, which the test puts into {@code JAVA_TOOL_OPTIONS} beside the agent.
 * Without that property the agent runs the first-start scenarios S0 and S1.
 * <p>
 * It carries the made-up passwords of the run: they reach the agent through this file in the
 * throwaway home and nowhere else.
 */
public final class SmokePlan
{

	/** The system property that names the plan file */
	public static final String PROPERTY = "mystic.crypt.ui.release.smoke.plan";

	/**
	 * The scenario key: which of {@link #START}, {@link #BUILD}, {@link #VERIFY}, {@link #KEY_FILE}
	 * and {@link #LOCKED} to run
	 */
	public static final String SCENARIO = "scenario";

	/** S0 and S1: the sign-in dialog appears, Help > Info names the version */
	public static final String START = "start";

	/** S2: a database is created and filled by hand, saved, and the application ended */
	public static final String BUILD = "build";

	/** S3: the database is opened after the restart and read back, and the application ended */
	public static final String VERIFY = "verify";

	/**
	 * S4: a database with a master password and a key file is locked, its key file is moved away,
	 * foreign keys are offered, and it is unlocked with its own factors
	 */
	public static final String KEY_FILE = "keyfile";

	/**
	 * S5: "Close a locked database after minutes" is set to one minute, the database is locked and
	 * the minute is waited out, and opening it again asks for both factors
	 */
	public static final String LOCKED = "locked";

	/**
	 * S6, run by the PREVIOUS release: a database is created and filled by hand, a KeePass file is
	 * imported through File &gt; Import, everything is read and the database saved
	 */
	public static final String UPGRADE_WRITE = "upgradewrite";

	/**
	 * S7, run by the candidate over that installation: the previous release's database is opened
	 * and read, a masked row is copied, an entry is changed, saved, locked and unlocked
	 */
	public static final String UPGRADE_OPEN = "upgradeopen";

	/** S7, a new process of the candidate: the database is opened again and read */
	public static final String UPGRADE_REOPEN = "upgradereopen";

	/**
	 * S8: a start in a profile of its own, which creates the database when it is not there, reads
	 * the look it comes up in and, when the plan names one, chooses another in View &gt; Look and
	 * Feel
	 */
	public static final String LOOK = "look";

	/**
	 * S9: a start in a profile of its own, which creates the database when it is not there and
	 * signs in with the keyboard alone when it is, reads the look and the view it comes up in and,
	 * when the plan names them, chooses others in the settings dialog
	 */
	public static final String SETTINGS = "settings";

	/**
	 * The key of the look to choose, in View &gt; Look and Feel (S8) or in the settings dialog
	 * (S9), absent for none
	 */
	public static final String LOOK_CHOICE = "look.choice";

	/** The key of the view to choose in the settings dialog, absent for none */
	public static final String VIEW_CHOICE = "view.choice";

	/** The key of the path of the KeePass file the previous release imports */
	public static final String KEEPASS_FILE = "keepass.file";

	/** The key of the password of that KeePass file */
	public static final String KEEPASS_SECRET = "keepass.secret";

	/** The key of the database file's path */
	public static final String DATABASE = "database";

	/** The key of the directory that holds the files the entry gets attached */
	public static final String ATTACHMENTS = "attachments";

	/** The key of the directory the attachments are written out to with "Save to" */
	public static final String WRITTEN = "written";

	/**
	 * The key of the path of a foreign key file in PEM PKCS#1, the format "Create key file..."
	 * writes
	 */
	public static final String FOREIGN_PKCS1 = "foreign.pkcs1";

	/** The key of the path of a foreign key file in PEM PKCS#8 */
	public static final String FOREIGN_PKCS8 = "foreign.pkcs8";

	/** The key of the master password */
	public static final String MASTER_SECRET = "master.secret";

	private static final String ENTRY_SECRET_PREFIX = "entry.secret.";

	private final Properties values;

	private SmokePlan(final Properties values)
	{
		this.values = values;
	}

	/**
	 * Reads the plan the start was given, or the plan of the first start when it was given none
	 *
	 * @return the plan
	 */
	static SmokePlan fromSystemProperty()
	{
		String file = System.getProperty(PROPERTY, "");
		if (file.isBlank())
		{
			Properties first = new Properties();
			first.setProperty(SCENARIO, START);
			return new SmokePlan(first);
		}
		return read(Path.of(file));
	}

	/**
	 * Reads a plan file
	 *
	 * @param file
	 *            the properties file, UTF-8
	 * @return the plan
	 */
	static SmokePlan read(final Path file)
	{
		Properties values = new Properties();
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8))
		{
			values.load(reader);
		}
		catch (IOException failed)
		{
			throw new UncheckedIOException("the release smoke could not read its plan " + file,
				failed);
		}
		return new SmokePlan(values);
	}

	/**
	 * The key under which a plan holds the password of an entry
	 *
	 * @param title
	 *            the entry's title
	 * @return the key
	 */
	public static String entryPasswordKey(final String title)
	{
		return ENTRY_SECRET_PREFIX + title;
	}

	String scenario()
	{
		return required(SCENARIO);
	}

	Path database()
	{
		return Path.of(required(DATABASE));
	}

	Path attachments()
	{
		return Path.of(required(ATTACHMENTS));
	}

	Path written()
	{
		return Path.of(required(WRITTEN));
	}

	Path foreignKey(final String key)
	{
		return Path.of(required(key));
	}

	Path keepassFile()
	{
		return Path.of(required(KEEPASS_FILE));
	}

	String keepassPassword()
	{
		return required(KEEPASS_SECRET);
	}

	/** The look to choose, or an empty text when the scenario chooses none */
	String lookChoice()
	{
		return values.getProperty(LOOK_CHOICE, "");
	}

	/** Counter-run only: the key pressed after the password */
	String counterRunKey()
	{
		return values.getProperty("counter.run.key", "Return");
	}

	/** The view to choose, or an empty text when the scenario chooses none */
	String viewChoice()
	{
		return values.getProperty(VIEW_CHOICE, "");
	}

	String masterPassword()
	{
		return required(MASTER_SECRET);
	}

	String entryPassword(final String title)
	{
		return required(entryPasswordKey(title));
	}

	private String required(final String key)
	{
		String value = values.getProperty(key);
		if (value == null)
		{
			throw new IllegalStateException("the release smoke's plan has no " + key);
		}
		return value;
	}
}
