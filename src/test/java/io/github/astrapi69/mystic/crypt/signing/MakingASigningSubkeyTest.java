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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;

import org.bouncycastle.bcpg.PublicKeyPacket;
import org.bouncycastle.openpgp.PGPException;
import org.bouncycastle.openpgp.api.OpenPGPCertificate.OpenPGPComponentKey;
import org.bouncycastle.openpgp.api.OpenPGPKey;
import org.bouncycastle.openpgp.api.bc.BcOpenPGPApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer.Outcome;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest.Algorithm;

/**
 * A signing subkey made through the hardened child, the real one: this JVM's java starts the
 * application with {@code --cli release-key add-subkey}, and the primary key is a throwaway made
 * here at run time and protected by a passphrase made up per run (#642)
 */
class MakingASigningSubkeyTest
{

	@TempDir
	Path directory;

	private final String passphrase = TestPasswords.throwaway();

	private final LocalDate expires = LocalDate.now(ZoneOffset.UTC).plusYears(2);

	private Path primaryKeyFile;

	private Path subkeyFile;

	private String fingerprint;

	@BeforeEach
	void writeAThrowawayPrimaryKey() throws IOException, PGPException
	{
		OpenPGPKey key = new BcOpenPGPApi()
			.generateKey(PublicKeyPacket.VERSION_4,
				Date.from(Instant.now().minus(1, ChronoUnit.DAYS)))
			.withPrimaryKey(generator -> generator.generateLegacyEd25519KeyPair())
			.addUserId("Throwaway <throwaway@example.invalid>").build(passphrase.toCharArray());
		primaryKeyFile = Files.writeString(directory.resolve("release-key-primary-secret.asc"),
			key.toAsciiArmoredString(), StandardCharsets.US_ASCII);
		subkeyFile = directory.resolve("release-key-signing-secret.asc");
		fingerprint = HexFormat.of().withUpperCase().formatHex(key.getFingerprint());
	}

	private OpenPgpSubkeyRequest request()
	{
		return new OpenPgpSubkeyRequest(primaryKeyFile, fingerprint, Algorithm.ED25519, expires,
			subkeyFile);
	}

	@Test
	@DisplayName("the file holds the new signing subkey, bound to the primary key until the day asked for, and no secret part of the primary key")
	void theChildWritesTheSubkeyAlone() throws IOException
	{
		byte[] before = Files.readAllBytes(primaryKeyFile);
		char[] given = passphrase.toCharArray();

		OpenPgpKeyMaintenanceAnswer answer = new KeyMaintenanceForPlugins()
			.makeSigningSubkey(request(), given);

		assertEquals(Outcome.DONE, answer.outcome(), answer.toString());
		assertTrue(answer.detail().startsWith("made: " + subkeyFile), answer.toString());
		assertArrayEquals(new char[given.length], given, "the passphrase was overwritten");
		OpenPGPKey written = new BcOpenPGPApi().readKeyOrCertificate()
			.parseKey(Files.readString(subkeyFile, StandardCharsets.US_ASCII));
		assertEquals(fingerprint,
			HexFormat.of().withUpperCase().formatHex(written.getFingerprint()));
		assertTrue(written.getPrimarySecretKey().getPGPSecretKey().isPrivateKeyEmpty(),
			"only a stub of the primary key");
		List<OpenPGPComponentKey> signing = written.getSigningKeys().stream()
			.filter(key -> !key.isPrimaryKey()).toList();
		assertEquals(1, signing.size(), "the one new subkey");
		assertEquals(Date.from(expires.atStartOfDay(ZoneOffset.UTC).toInstant()),
			signing.getFirst().getKeyExpirationDate());
		assertArrayEquals(before, Files.readAllBytes(primaryKeyFile), "the primary key's file");
	}

	@Test
	@DisplayName("a wrong passphrase is refused, and no file is written")
	void aWrongPassphraseMakesNothing() throws IOException
	{
		OpenPgpKeyMaintenanceAnswer answer = new KeyMaintenanceForPlugins()
			.makeSigningSubkey(request(), TestPasswords.throwawayChars());

		assertEquals(Outcome.REFUSED, answer.outcome(), answer.toString());
		assertFalse(Files.exists(subkeyFile), "nothing is written");
	}

	@Test
	@DisplayName("a file that is there is not overwritten")
	void aFileThatIsThereStays() throws IOException
	{
		Files.writeString(subkeyFile, "an earlier key");

		OpenPgpKeyMaintenanceAnswer answer = new KeyMaintenanceForPlugins()
			.makeSigningSubkey(request(), passphrase.toCharArray());

		assertEquals(Outcome.FAILED, answer.outcome(), answer.toString());
		assertEquals("an earlier key", Files.readString(subkeyFile));
	}

	@Test
	@DisplayName("a primary key's file that other accounts can read is noted")
	void aFileOthersCanReadIsNoted() throws IOException
	{
		assumeTrue(Files.getFileAttributeView(primaryKeyFile, PosixFileAttributeView.class) != null,
			"this file system has permissions for others");
		Files.setPosixFilePermissions(primaryKeyFile, PosixFilePermissions.fromString("rw-r--r--"));

		OpenPgpKeyMaintenanceAnswer answer = new KeyMaintenanceForPlugins()
			.makeSigningSubkey(request(), passphrase.toCharArray());

		assertEquals(Outcome.DONE, answer.outcome(), answer.toString());
		assertTrue(
			answer.notes().stream()
				.anyMatch(note -> note.startsWith("other accounts can read '" + primaryKeyFile)),
			answer.toString());
	}
}
