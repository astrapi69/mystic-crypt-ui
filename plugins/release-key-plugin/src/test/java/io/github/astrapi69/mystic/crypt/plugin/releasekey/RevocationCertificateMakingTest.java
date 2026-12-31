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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpKeyMaintenanceAnswer.Outcome;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpRevocationCertificateRequest;

/**
 * How the window's content becomes a request for a revocation certificate and the answer becomes
 * what it says
 */
class RevocationCertificateMakingTest
{

	private static final String FINGERPRINT = "0123456789ABCDEF0123456789ABCDEF01234567";

	private static final String APART = "Keep it apart from the key, on paper for one. The file "
		+ "says how it is used on the day it is needed.";

	private static final String BESIDE = "It lies beside the primary key: move it to another "
		+ "place, since whoever loses the one then loses the other as well.";

	@TempDir
	Path medium;

	@TempDir
	Path otherPlace;

	private Path primaryKeyFile;

	private RevocationCertificatePanelModel model;

	@BeforeEach
	void fillTheWindow() throws IOException
	{
		primaryKeyFile = Files.writeString(medium.resolve("primary.asc"), "a throwaway file");
		model = new RevocationCertificatePanelModel();
		model.setPrimaryKey(new SigningKey(FINGERPRINT, true, "rsa4096", null, "Release Test"));
		model.setPrimaryKeyFile(primaryKeyFile.toString());
		model.setCertificateFile(otherPlace.resolve("revoke.asc").toString());
	}

	@Test
	@DisplayName("a filled window is the request it shows, blanks around a name are not part of it")
	void requestFor_isWhatTheWindowHolds()
	{
		model.setPrimaryKeyFile(" " + primaryKeyFile + " ");

		assertEquals(new OpenPgpRevocationCertificateRequest(primaryKeyFile, FINGERPRINT,
			otherPlace.resolve("revoke.asc")), RevocationCertificateMaking.requestFor(model));
	}

	static Stream<Arguments> whatIsMissing()
	{
		return Stream.of(
			refusal("no release key", (model, medium) -> model.setPrimaryKey(null),
				"choose the release key that gets the certificate"),
			refusal("no file of the primary key", (model, medium) -> model.setPrimaryKeyFile(" "),
				"choose the file with the secret part of the primary key"),
			refusal("a file of the primary key that is not there",
				(model, medium) -> model.setPrimaryKeyFile(medium.resolve("gone.asc").toString()),
				"%s/gone.asc is not a file"),
			refusal("no new file", (model, medium) -> model.setCertificateFile(""),
				"choose the new file for the certificate"),
			refusal("a new file that is there",
				(model, medium) -> model
					.setCertificateFile(medium.resolve("primary.asc").toString()),
				"%s/primary.asc is there already, and a key is never overwritten: choose another "
					+ "name"),
			refusal("a new file in a folder that is not there",
				(model, medium) -> model
					.setCertificateFile(medium.resolve("none").resolve("revoke.asc").toString()),
				"there is no folder %s/none"));
	}

	private static Arguments refusal(final String description,
		final BiConsumer<RevocationCertificatePanelModel, Path> change, final String expected)
	{
		return Arguments.of(description, change, expected);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("whatIsMissing")
	@DisplayName("what is missing or cannot be is refused with the reason")
	void requestFor_refuses(final String description,
		final BiConsumer<RevocationCertificatePanelModel, Path> change, final String expected)
	{
		change.accept(model, medium);

		assertEquals(expected.replace("%s", medium.toString()),
			assertThrows(IllegalArgumentException.class,
				() -> RevocationCertificateMaking.requestFor(model)).getMessage());
	}

	private KeyReport reportOf(final Outcome outcome, final String detail, final String... notes)
		throws IOException
	{
		OpenPgpRevocationCertificateRequest request = RevocationCertificateMaking.requestFor(model);
		char[] passphrase = ("throwaway-" + UUID.randomUUID()).toCharArray();
		return RevocationCertificateMaking.make(request, passphrase, (asked, given) -> {
			assertSame(request, asked);
			assertSame(passphrase, given);
			return new OpenPgpKeyMaintenanceAnswer(outcome, detail, List.of(notes));
		});
	}

	@Test
	@DisplayName("a certificate that was made is reported with its file, the words of the command, "
		+ "a line for each note and where it belongs")
	void make_reportsWhatWasMade() throws IOException
	{
		KeyReport report = reportOf(Outcome.DONE, "written: the file", "memory is not locked",
			"others can read it");

		assertTrue(report.done());
		assertEquals("The revocation certificate is in " + otherPlace.resolve("revoke.asc"),
			report.message());
		assertEquals(
			"written: the file\nNote: memory is not locked\nNote: others can read it\n" + APART,
			report.details());
	}

	@Test
	@DisplayName("a certificate beside the primary key is to be moved")
	void make_saysWhenItLiesBesideThePrimaryKey() throws IOException
	{
		model.setCertificateFile(medium.resolve("revoke.asc").toString());

		assertEquals("written: the file\n" + BESIDE,
			reportOf(Outcome.DONE, "written: the file").details());
	}

	@ParameterizedTest(name = "{0}")
	@CsvSource({ "REFUSED,the passphrase is wrong", "FAILED,the passphrase is wrong",
			"NOT_HARDENED,'The process that works with the key is not protected as it has to be, "
				+ "so it was not given the passphrase: the passphrase is wrong'" })
	@DisplayName("a certificate that was not made is reported with the reason, and not where it "
		+ "belongs")
	void make_reportsWhyNoneWasMade(final Outcome outcome, final String expected) throws IOException
	{
		KeyReport report = reportOf(outcome, "error: the passphrase is wrong");

		assertFalse(report.done());
		assertEquals("No revocation certificate was made", report.message());
		assertEquals(expected, report.details());
	}

	@Test
	@DisplayName("what turns the reading direction is not shown as it is")
	void make_showsNothingThatTurnsTheReadingDirection() throws IOException
	{
		assertEquals("a?b\nNote: c?d\n" + APART,
			reportOf(Outcome.DONE, "a\u202Eb", "c\u202Ed").details());
	}
}
