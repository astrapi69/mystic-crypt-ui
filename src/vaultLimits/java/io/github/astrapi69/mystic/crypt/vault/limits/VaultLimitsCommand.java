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
package io.github.astrapi69.mystic.crypt.vault.limits;

import java.io.File;
import java.io.PrintStream;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.app.file.xml.VaultNeedsItsKeyFileException;
import io.github.astrapi69.mystic.crypt.app.file.xml.VaultNeedsItsPasswordException;
import io.github.astrapi69.mystic.crypt.app.file.xml.VaultOpensWithTheKeyFileAloneException;
import io.github.astrapi69.mystic.crypt.app.file.xml.VaultOpensWithThePasswordAloneException;
import io.github.astrapi69.mystic.crypt.vault.VaultCloseSupport;
import io.github.astrapi69.mystic.crypt.vault.content.MappedDocument;
import io.github.astrapi69.mystic.crypt.vault.content.MappingContext;
import io.github.astrapi69.mystic.crypt.vault.content.VaultContentLimits;
import io.github.astrapi69.mystic.crypt.vault.content.VaultContentMapper;
import io.github.astrapi69.mystic.crypt.vault.content.VaultMappingException;
import io.github.astrapi69.mystic.crypt.vault.json.JsonFormatException;

/**
 * What {@code make measure-vault-limits} does, without a console of its own: it opens one vault the
 * way the application does, maps it to the 9.0 document with {@link VaultContentMapper}, prints
 * what it measures and overwrites everything it decoded. It prints numbers and the name of one
 * member kind, and on a failure the types of the exceptions, never a message, since the messages of
 * the readers can name text of the vault. It writes nothing.
 */
final class VaultLimitsCommand
{

	/** The measurement was printed. */
	static final int MEASURED = 0;

	/** The mapper or the writer refused the vault: a finding for the maintainer. */
	static final int REFUSED = 1;

	/** The vault could not be opened, or the measuring failed for another reason. */
	static final int FAILED = 2;

	/** Nothing was started: the arguments are wrong or there is no terminal to ask on. */
	static final int NOT_STARTED = 3;

	/**
	 * The JVM ran out of memory or stack: the vault is not measured, which is no finding about it.
	 */
	static final int EXHAUSTED = 4;

	private static final int TYPES_NAMED = 6;

	/**
	 * Said when the vault was opened with a factor too many or too few, by the exception that tells
	 * which, with no text of the vault in it.
	 */
	private static final Map<Class<? extends Exception>, String> HINTS = Map.of(
		VaultNeedsItsKeyFileException.class,
		"the vault needs its key file as well; it is opened with KEYFILE=<file>",
		VaultNeedsItsPasswordException.class,
		"the vault needs its master password as well; it is asked for at the prompt",
		VaultOpensWithTheKeyFileAloneException.class,
		"the vault opens with its key file alone; the password at the prompt stays empty",
		VaultOpensWithThePasswordAloneException.class,
		"the vault opens with its master password alone, without KEYFILE");

	private static final String USAGE = "usage: measure-vault-limits <vault file> [<key file>]";

	private VaultLimitsCommand()
	{
	}

	/**
	 * Runs the command.
	 *
	 * @param arguments
	 *            the vault file and, optionally, the key file; paths, which are no secret
	 * @param prompt
	 *            asks for the password on the terminal; null when there is no terminal, which
	 *            refuses the run: the password is never taken from an argument, an environment
	 *            variable or a piped input
	 * @param out
	 *            where the numbers go
	 * @param err
	 *            where a refusal or a failure is told
	 * @return the exit code
	 */
	static int execute(final String[] arguments, final PasswordPrompt prompt, final PrintStream out,
		final PrintStream err)
	{
		if (arguments.length < 1 || arguments.length > 2)
		{
			err.println(USAGE);
			return NOT_STARTED;
		}
		if (prompt == null)
		{
			err.println(
				"not started: there is no terminal to ask for the password on. The password "
					+ "is read from the console only, never from an argument, an environment variable "
					+ "or a pipe. Start it from a terminal.");
			return NOT_STARTED;
		}
		File vault = new File(arguments[0]);
		File keyFile = arguments.length == 2 ? new File(arguments[1]) : null;
		if (!vault.isFile() || keyFile != null && !keyFile.isFile())
		{
			err.println("not started: the vault file or the key file is no file. " + USAGE);
			return NOT_STARTED;
		}
		char[] password = prompt.read(keyFile == null
			? "Master password of the vault: "
			: "Master password of the vault (empty: the key file alone): ");
		try
		{
			if (keyFile == null && (password == null || password.length == 0))
			{
				err.println("not started: a vault without a key file needs its master password.");
				return NOT_STARTED;
			}
			return open(vault, password, keyFile, out, err);
		}
		finally
		{
			if (password != null)
			{
				Arrays.fill(password, '\0');
			}
		}
	}

	private static int open(final File vault, final char[] password, final File keyFile,
		final PrintStream out, final PrintStream err)
	{
		ApplicationModelBean model;
		try
		{
			model = VaultOpening.open(vault, password, keyFile);
		}
		catch (VirtualMachineError exhausted)
		{
			return exhausted(exhausted, err);
		}
		catch (Exception failure)
		{
			err.println("the vault could not be opened: " + typesOf(failure)
				+ " (the messages are not printed: they can name text of the vault)");
			hintFor(failure).ifPresent(err::println);
			return FAILED;
		}
		return measure(model, MappingContext.now(), out, err);
	}

	/**
	 * Maps the opened model, measures the document and prints the numbers. The model, the mapped
	 * document and its attachments are overwritten when it returns, whatever happened.
	 *
	 * @param model
	 *            the opened model, which this closes
	 * @param context
	 *            the clock and the id source of the mapping
	 * @param out
	 *            where the numbers go
	 * @param err
	 *            where a refusal or a failure is told
	 * @return the exit code
	 */
	static int measure(final ApplicationModelBean model, final MappingContext context,
		final PrintStream out, final PrintStream err)
	{
		try
		{
			MappedDocument mapped = VaultContentMapper.toDocument(model, context);
			VaultLimitsMeasurement measurement = VaultLimitsMeasurer.measureAndWipe(mapped);
			VaultLimitsReport.lines(measurement, VaultContentLimits.STARTING_VALUES)
				.forEach(out::println);
			return MEASURED;
		}
		catch (VaultMappingException refusal)
		{
			err.println("the mapper refused the vault: " + RefusalKind.of(refusal)
				+ ". This is a finding: the vault cannot be migrated as it is.");
			return REFUSED;
		}
		catch (JsonFormatException refusal)
		{
			err.println("the writer refused the mapped document: " + typesOf(refusal)
				+ " (the message is not printed: it can name text of the vault). This is a finding.");
			return REFUSED;
		}
		catch (VirtualMachineError exhausted)
		{
			return exhausted(exhausted, err);
		}
		catch (RuntimeException failure)
		{
			err.println("the measuring failed: " + typesOf(failure));
			return FAILED;
		}
		finally
		{
			VaultCloseSupport.closeVault(model);
		}
	}

	private static int exhausted(final VirtualMachineError error, final PrintStream err)
	{
		err.println("not measured: the JVM stopped with " + error.getClass().getSimpleName()
			+ ". This says nothing about the vault. Give the JVM more heap: make measure-vault-limits"
			+ " ... XMX=4g (the largest vaults need more than the default).");
		return EXHAUSTED;
	}

	private static Optional<String> hintFor(final Throwable failure)
	{
		return Stream.iterate(failure, Objects::nonNull, Throwable::getCause)
			.map(cause -> HINTS.get(cause.getClass())).filter(Objects::nonNull).findFirst();
	}

	/** The simple names of the types along the chain of causes, which name no text of the vault. */
	static String typesOf(final Throwable failure)
	{
		StringBuilder types = new StringBuilder();
		Throwable current = failure;
		for (int depth = 0; current != null && depth < TYPES_NAMED; depth++)
		{
			types.append(depth == 0 ? "" : " <- ").append(current.getClass().getSimpleName());
			current = current.getCause();
		}
		return types.toString();
	}
}
