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
import java.time.LocalDate;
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
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest;
import io.github.astrapi69.mystic.crypt.plugin.api.OpenPgpSubkeyRequest.Algorithm;

/**
 * What the window holds as a request, and what it says about the answer
 */
class SubkeyMakingTest
{

	private static final LocalDate TODAY = LocalDate.of(2026, 12, 31);

	private static final String FINGERPRINT = "0123456789ABCDEF0123456789ABCDEF01234567";

	@TempDir
	Path medium;

	private Path primaryKeyFile;

	private NewSubkeyPanelModel model;

	@BeforeEach
	void fillTheWindow() throws IOException
	{
		primaryKeyFile = Files.writeString(medium.resolve("primary.asc"), "a throwaway file");
		model = new NewSubkeyPanelModel();
		model.setPrimaryKey(new SigningKey(FINGERPRINT, true, "rsa4096", null, "Release Test"));
		model.setPrimaryKeyFile(primaryKeyFile.toString());
		model.setExpires("2028-12-31");
		model.setSubkeyFile(medium.resolve("subkey.asc").toString());
	}

	@Test
	@DisplayName("a filled window is the request it shows, blanks around a name or a day are not "
		+ "part of it")
	void requestFor_isWhatTheWindowHolds()
	{
		model.setPrimaryKeyFile(" " + primaryKeyFile + " ");
		model.setExpires(" 2028-12-31 ");
		model.setAlgorithm(Algorithm.ED25519);

		assertEquals(
			new OpenPgpSubkeyRequest(primaryKeyFile, FINGERPRINT, Algorithm.ED25519,
				LocalDate.of(2028, 12, 31), medium.resolve("subkey.asc")),
			SubkeyMaking.requestFor(model, TODAY));
	}

	static Stream<Arguments> whatIsMissing()
	{
		return Stream.of(
			refusal("no release key", (model, medium) -> model.setPrimaryKey(null),
				"choose the release key that gets the subkey"),
			refusal("no file of the primary key", (model, medium) -> model.setPrimaryKeyFile(" "),
				"choose the file with the secret part of the primary key"),
			refusal("a file of the primary key that is not there",
				(model, medium) -> model.setPrimaryKeyFile(medium.resolve("gone.asc").toString()),
				"%s/gone.asc is not a file"),
			refusal("a folder as the file of the primary key",
				(model, medium) -> model.setPrimaryKeyFile(medium.toString()), "%s is not a file"),
			refusal("no day", (model, medium) -> model.setExpires(""),
				"type the day the subkey expires as year-month-day, for example 2028-12-31"),
			refusal("a day there is not", (model, medium) -> model.setExpires("2027-02-30"),
				"type the day the subkey expires as year-month-day, for example 2028-12-31"),
			refusal("a day written another way", (model, medium) -> model.setExpires("31.12.2028"),
				"type the day the subkey expires as year-month-day, for example 2028-12-31"),
			refusal("today", (model, medium) -> model.setExpires("2026-12-31"),
				"the subkey has to expire after today, not on 2026-12-31"),
			refusal("yesterday", (model, medium) -> model.setExpires("2026-12-30"),
				"the subkey has to expire after today, not on 2026-12-30"),
			refusal("no new file", (model, medium) -> model.setSubkeyFile(""),
				"choose the new file for the subkey"),
			refusal("a new file that is there",
				(model, medium) -> model.setSubkeyFile(medium.resolve("primary.asc").toString()),
				"%s/primary.asc is there already, and a key is never overwritten: choose another "
					+ "name"),
			refusal("a new file in a folder that is not there",
				(model, medium) -> model
					.setSubkeyFile(medium.resolve("none").resolve("subkey.asc").toString()),
				"there is no folder %s/none"));
	}

	private static Arguments refusal(final String description,
		final BiConsumer<NewSubkeyPanelModel, Path> change, final String expected)
	{
		return Arguments.of(description, change, expected);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("whatIsMissing")
	@DisplayName("what is missing or cannot be is refused with the reason")
	void requestFor_refuses(final String description,
		final BiConsumer<NewSubkeyPanelModel, Path> change, final String expected)
	{
		change.accept(model, medium);

		assertEquals(expected.replace("%s", medium.toString()),
			assertThrows(IllegalArgumentException.class,
				() -> SubkeyMaking.requestFor(model, TODAY)).getMessage());
	}

	@Test
	@DisplayName("tomorrow is a day a subkey can expire on")
	void requestFor_takesTomorrow()
	{
		model.setExpires("2027-01-01");

		assertEquals(LocalDate.of(2027, 1, 1), SubkeyMaking.requestFor(model, TODAY).expires());
	}

	@Test
	@DisplayName("a link that leads nowhere is there as well, and is not written through")
	void requestFor_refusesALinkThatLeadsNowhere() throws IOException
	{
		Files.createSymbolicLink(medium.resolve("subkey.asc"), medium.resolve("nowhere"));

		assertTrue(assertThrows(IllegalArgumentException.class,
			() -> SubkeyMaking.requestFor(model, TODAY)).getMessage()
				.startsWith(medium.resolve("subkey.asc") + " is there already"));
	}

	@ParameterizedTest(name = "[{0}]")
	@CsvSource({ "/medium/primary.asc,/medium/release-key-signing-secret.asc",
			"primary.asc,release-key-signing-secret.asc", "'',''", "' ',''" })
	@DisplayName("the new file is proposed beside the file of the primary key")
	void proposedFileFor_isBesideThePrimaryKey(final String typed, final String proposed)
	{
		assertEquals(proposed, SubkeyMaking.proposedFileFor(typed));
	}

	@Test
	@DisplayName("a name no file can have proposes nothing")
	void proposedFileFor_isEmptyForNoFileName()
	{
		assertEquals("", SubkeyMaking.proposedFileFor("a\0b"));
	}

	private KeyReport reportOf(final Outcome outcome, final String detail, final String... notes)
		throws IOException
	{
		OpenPgpSubkeyRequest request = SubkeyMaking.requestFor(model, TODAY);
		char[] passphrase = ("throwaway-" + UUID.randomUUID()).toCharArray();
		return SubkeyMaking.make(request, passphrase, (asked, given) -> {
			assertSame(request, asked);
			assertSame(passphrase, given);
			return new OpenPgpKeyMaintenanceAnswer(outcome, detail, List.of(notes));
		});
	}

	@Test
	@DisplayName("a subkey that was made is reported with its file, the words of the command and a "
		+ "line for each note")
	void make_reportsWhatWasMade() throws IOException
	{
		KeyReport report = reportOf(Outcome.DONE, "made: the file", "memory is not locked",
			"others can read it");

		assertTrue(report.done());
		assertEquals("The new signing subkey is in " + medium.resolve("subkey.asc"),
			report.message());
		assertEquals("made: the file\nNote: memory is not locked\nNote: others can read it",
			report.details());
	}

	@ParameterizedTest(name = "{0}")
	@CsvSource({ "REFUSED,the passphrase is wrong", "FAILED,the passphrase is wrong",
			"NOT_HARDENED,'The process that works with the key is not protected as it has to be, "
				+ "so it was not given the passphrase: the passphrase is wrong'" })
	@DisplayName("a subkey that was not made is reported with the reason")
	void make_reportsWhyNoneWasMade(final Outcome outcome, final String expected) throws IOException
	{
		KeyReport report = reportOf(outcome, "error: the passphrase is wrong");

		assertFalse(report.done());
		assertEquals("No subkey was made", report.message());
		assertEquals(expected, report.details());
	}

	@Test
	@DisplayName("what turns the reading direction is not shown as it is")
	void make_showsNothingThatTurnsTheReadingDirection() throws IOException
	{
		assertEquals("a?b\nNote: c?d", reportOf(Outcome.DONE, "a\u202Eb", "c\u202Ed").details());
	}
}
