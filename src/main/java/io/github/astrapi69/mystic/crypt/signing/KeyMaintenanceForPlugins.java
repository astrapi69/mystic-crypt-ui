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
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import io.github.astrapi69.mystic.crypt.hardened.ChildAnswer;
import io.github.astrapi69.mystic.crypt.hardened.ChildTask;
import io.github.astrapi69.mystic.crypt.hardened.HardenedChild;
import io.github.astrapi69.mystic.crypt.hardened.Hardening;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyCopyRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenance;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer.Outcome;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpRevocationCertificateRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyExtensionRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest.Algorithm;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRevocationRequest;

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
		 * @param passphrases
		 *            the passphrases the command reads, one line each and in this order,
		 *            overwritten before this returns
		 * @return how it ended
		 * @throws IOException
		 *             if the child could not be started or talked to
		 */
		ChildAnswer run(ChildTask task, char[]... passphrases) throws IOException;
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

	@Override
	public OpenPgpKeyMaintenanceAnswer extendSubkey(final OpenPgpSubkeyExtensionRequest request,
		final char[] passphrase) throws IOException
	{
		return answerOf(hardenedRun.run(
			new ChildTask(List.of("release-key", "extend-subkey", "--secret-key",
				request.primaryKeyFile().toString(), "--certificate",
				request.certificateFile().toString(), "--subkey", request.subkeyFingerprint(),
				"--expires", request.expires().toString(), "--out",
				request.extendedFile().toString(), "--passphrase-stdin"), KEY_TIMEOUT),
			passphrase));
	}

	@Override
	public OpenPgpKeyMaintenanceAnswer revokeSubkey(final OpenPgpSubkeyRevocationRequest request,
		final char[] passphrase) throws IOException
	{
		return answerOf(
			hardenedRun.run(
				new ChildTask(List.of("release-key", "revoke-subkey", "--secret-key",
					request.primaryKeyFile().toString(), "--certificate",
					request.certificateFile().toString(), "--subkey", request.subkeyFingerprint(),
					"--reason", request.reason().name().toLowerCase(Locale.ROOT), "--out",
					request.revokedFile().toString(), "--passphrase-stdin"), KEY_TIMEOUT),
				passphrase));
	}

	@Override
	public OpenPgpKeyMaintenanceAnswer makeRevocationCertificate(
		final OpenPgpRevocationCertificateRequest request, final char[] passphrase)
		throws IOException
	{
		return answerOf(
			hardenedRun.run(new ChildTask(
				List.of("release-key", "revocation-certificate", "--secret-key",
					request.primaryKeyFile().toString(), "--key", request.primaryKeyFingerprint(),
					"--out", request.certificateFile().toString(), "--passphrase-stdin"),
				KEY_TIMEOUT), passphrase));
	}

	/**
	 * {@inheritDoc}
	 * <p>
	 * An empty passphrase of the copy is refused before a child is started: the command takes an
	 * empty second line for the rest of the first one and reads on, into the zeros the child is
	 * sent after its lines
	 */
	@Override
	public OpenPgpKeyMaintenanceAnswer copySecretKeys(final OpenPgpKeyCopyRequest request,
		final char[] passphrase, final char[] copyPassphrase) throws IOException
	{
		if (copyPassphrase.length == 0)
		{
			Arrays.fill(passphrase, '\0');
			return new OpenPgpKeyMaintenanceAnswer(Outcome.REFUSED,
				"a passphrase of the copy is required: no secret key is written without one",
				List.of());
		}
		List<String> command = new ArrayList<>(List.of("release-key", "copy-secret", "--secret-key",
			request.secretKeyFile().toString(), "--out", request.copyFile().toString()));
		if (request.certificateFile() != null)
		{
			command.addAll(List.of("--certificate", request.certificateFile().toString()));
		}
		request.fingerprints()
			.forEach(fingerprint -> command.addAll(List.of("--key", fingerprint)));
		command.add("--passphrase-stdin");
		return answerOf(
			hardenedRun.run(new ChildTask(command, KEY_TIMEOUT), passphrase, copyPassphrase));
	}

	/**
	 * {@inheritDoc}
	 * <p>
	 * The command checks the signature with the certificate of the key before it writes it, so one
	 * that is written is a valid one
	 */
	@Override
	public OpenPgpKeyMaintenanceAnswer tryToSign(final Path secretKeyFile, final String fingerprint,
		final char[] passphrase) throws IOException
	{
		try
		{
			Path directory = Files.createTempDirectory("release-key-probe-");
			Path probe = directory.resolve("probe.txt");
			Path signature = directory.resolve("probe.txt.asc");
			try
			{
				Files.writeString(probe, "signed to try a key, and of no other use\n");
				return answerOf(hardenedRun.run(
					new ChildTask(List.of("sign-openpgp", "--in", probe.toString(), "--secret-key",
						secretKeyFile.toString(), "--key", fingerprint, "--signature",
						signature.toString(), "--passphrase-stdin"), KEY_TIMEOUT),
					passphrase));
			}
			finally
			{
				Files.deleteIfExists(signature);
				Files.deleteIfExists(probe);
				Files.delete(directory);
			}
		}
		finally
		{
			Arrays.fill(passphrase, '\0');
		}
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
