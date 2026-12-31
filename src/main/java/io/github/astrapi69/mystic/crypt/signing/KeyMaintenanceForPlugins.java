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
package io.github.astrapi69.mystic.crypt.signing;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;

import io.github.astrapi69.mystic.crypt.hardened.ChildAnswer;
import io.github.astrapi69.mystic.crypt.hardened.ChildTask;
import io.github.astrapi69.mystic.crypt.hardened.HardenedChild;
import io.github.astrapi69.mystic.crypt.hardened.Hardening;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenance;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer.Outcome;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest.Algorithm;

/**
 * What the host hands a plugin that makes or changes OpenPGP keys (#642): the commands of the
 * mystic-crypt library, each in a {@link HardenedChild} of its own
 */
public final class KeyMaintenanceForPlugins implements OpenPgpKeyMaintenance
{

	/** How long the child may take once it has the passphrase; it reads and writes small files */
	private static final Duration KEY_TIMEOUT = Duration.ofMinutes(2);

	/** Runs a command in the hardened child, {@link HardenedChild#run} in the application */
	@FunctionalInterface
	interface HardenedRun
	{

		/**
		 * Runs the command of the task
		 *
		 * @param task
		 *            what the child is asked to do
		 * @param passphrase
		 *            the passphrase the command reads, overwritten before this returns
		 * @return how it ended
		 * @throws IOException
		 *             if the child could not be started or talked to
		 */
		ChildAnswer run(ChildTask task, char[] passphrase) throws IOException;
	}

	private final HardenedRun hardenedRun;

	/**
	 * The maintenance that works in the hardened child of the application
	 */
	public KeyMaintenanceForPlugins()
	{
		this(HardenedChild::run);
	}

	KeyMaintenanceForPlugins(final HardenedRun hardenedRun)
	{
		this.hardenedRun = hardenedRun;
	}

	@Override
	public OpenPgpKeyMaintenanceAnswer makeSigningSubkey(final OpenPgpSubkeyRequest request,
		final char[] passphrase) throws IOException
	{
		return answerOf(hardenedRun.run(
			new ChildTask(List.of("release-key", "add-subkey", "--secret-key",
				request.primaryKeyFile().toString(), "--key", request.primaryKeyFingerprint(),
				"--out", request.subkeyFile().toString(), "--expires", request.expires().toString(),
				"--algorithm", nameOf(request.algorithm()), "--passphrase-stdin"), KEY_TIMEOUT),
			passphrase));
	}

	/** The name the command of the library knows the algorithm by */
	private static String nameOf(final Algorithm algorithm)
	{
		return switch (algorithm)
		{
			case RSA4096 -> "rsa4096";
			case ED25519 -> "ed25519";
		};
	}

	/** The answer of the child, with what the command remarked before what was not protected */
	private static OpenPgpKeyMaintenanceAnswer answerOf(final ChildAnswer answer)
	{
		Outcome outcome = switch (answer.outcome())
		{
			case DONE -> Outcome.DONE;
			case REFUSED -> Outcome.REFUSED;
			case FAILED -> Outcome.FAILED;
			case NOT_HARDENED -> Outcome.NOT_HARDENED;
		};
		List<String> notProtected = answer.hardening().map(Hardening::warnings).orElse(List.of());
		return new OpenPgpKeyMaintenanceAnswer(outcome, answer.detail(),
			Stream.concat(answer.remarks().stream(), notProtected.stream()).toList());
	}
}
