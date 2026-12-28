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
package io.github.astrapi69.mystic.crypt.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.mystic.crypt.app.file.UnreadableFileNotices;
import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport;
import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.Reason;
import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.Standing;
import io.github.astrapi69.mystic.crypt.plugin.PluginStartReport.ZipStatus;

/**
 * Which refused plugins the notice names at one start after the other. Each start reads the memo
 * from the configuration directory, as the application does
 */
class ToldPluginRefusalsTest
{

	private static final String CONTENT = "a".repeat(64);

	private static final String OTHER_CONTENT = "b".repeat(64);

	@TempDir
	File configurationDirectory;

	/** A memo that is set aside is published; without a listener it would wait for another test */
	@BeforeEach
	void listen()
	{
		UnreadableFileNotices.listen(notice -> {
		});
	}

	@AfterEach
	void stopListening()
	{
		UnreadableFileNotices.listen(null);
	}

	@Test
	@DisplayName("the first start names every refused zip and folder, and no loaded zip")
	void tell_nothingTold_namesEverythingRefused()
	{
		PluginStartReport report = withFolder(report(loaded("signed.zip"), refused("old.zip")),
			"loose");

		assertEquals(List.of("old.zip", "loose"), namedAtAStartWith(report));
	}

	@Test
	@DisplayName("what one start told no later start tells")
	void tell_sameRefusals_asksForNoDialog()
	{
		PluginStartReport report = withFolder(report(refused("old.zip"),
			withoutChecksum("broken.zip", Reason.UNREADABLE), loaded("signed.zip")), "loose");
		assertEquals(List.of("old.zip", "broken.zip", "loose"), namedAtAStartWith(report));

		assertEquals(List.of(), namedAtAStartWith(report), "the second start");
		assertEquals(List.of(), namedAtAStartWith(report), "the third start");
	}

	static Stream<Arguments> whatIsNew()
	{
		return Stream.of(
			Arguments.of("a second refused zip beside the one that was told", refused("old.zip"),
				List.of(refused("old.zip"), refused("second.zip")), List.of("second.zip")),
			Arguments.of("another content under the same name", refused("old.zip"),
				List.of(refused("old.zip", OTHER_CONTENT)), List.of("old.zip")),
			Arguments.of("the same content under another name", refused("old.zip"),
				List.of(refused("renamed.zip")), List.of("renamed.zip")),
			Arguments.of("a zip that can no longer be read", refused("old.zip"),
				List.of(withoutChecksum("old.zip", Reason.UNREADABLE)), List.of("old.zip")),
			Arguments.of("a zip without a checksum that is refused for another reason",
				withoutChecksum("old.zip", Reason.UNREADABLE),
				List.of(withoutChecksum("old.zip", Reason.NAME_CLASH)), List.of("old.zip")));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("whatIsNew")
	@DisplayName("only what is new or changed is told, never what was told already")
	void tell_newOrChanged_namesThatAlone(final String description, final ZipStatus told,
		final List<ZipStatus> zips, final List<String> expected)
	{
		namedAtAStartWith(report(told));

		assertEquals(expected, namedAtAStartWith(new PluginStartReport(zips, List.of(), List.of())),
			description);
	}

	@Test
	@DisplayName("a zip that was gone or loaded in between is told again when it is refused again")
	void tell_refusedAgain_namesItAgain()
	{
		namedAtAStartWith(report(refused("old.zip")));
		assertEquals(List.of(), namedAtAStartWith(report(loaded("old.zip"))));

		assertEquals(List.of("old.zip"), namedAtAStartWith(report(refused("old.zip"))));
	}

	@Test
	@DisplayName("a notice the user did not close counts as not told")
	void tell_closedByTheLock_namesItAtTheNextStart()
	{
		PluginStartReport report = report(refused("old.zip"));

		PluginStartNotice.tell(report, configurationDirectory, text -> false);

		assertEquals(List.of("old.zip"), namedAtAStartWith(report));
	}

	@Test
	@DisplayName("an application that ends while the notice is open told nothing, and forgot what was loaded")
	void tell_endedWhileOpen_namesBothAtTheNextStart()
	{
		namedAtAStartWith(report(refused("a.zip")));
		PluginStartReport anotherOne = report(loaded("a.zip"), refused("b.zip"));
		assertThrows(CancellationException.class,
			() -> PluginStartNotice.tell(anotherOne, configurationDirectory, text -> {
				throw new CancellationException("the application ended");
			}));

		assertEquals(List.of("a.zip", "b.zip"),
			namedAtAStartWith(report(refused("a.zip"), refused("b.zip"))));
	}

	@Test
	@DisplayName("the zips and folders a long notice only counted are named at the next start")
	void tell_moreThanTheNoticeNames_namesTheRestAtTheNextStart()
	{
		ZipStatus[] zips = IntStream.rangeClosed(1, 9)
			.mapToObj(number -> refused("p" + number + ".zip")).toArray(ZipStatus[]::new);
		PluginStartReport report = new PluginStartReport(Arrays.asList(zips), List.of(),
			List.of(Path.of("plugins", "loose1"), Path.of("plugins", "loose2")));
		PluginStartReport twelveZips = new PluginStartReport(IntStream.rangeClosed(1, 12)
			.mapToObj(number -> refused("q" + number + ".zip")).toList(), List.of(),
			List.of(Path.of("plugins", "loose3")));

		assertEquals(10, namedAtAStartWith(report).size());
		assertEquals(List.of("loose2"), namedAtAStartWith(report));
		assertEquals(10, namedAtAStartWith(twelveZips).size());
		assertEquals(List.of("q11.zip", "q12.zip", "loose3"), namedAtAStartWith(twelveZips));
		assertEquals(List.of(), namedAtAStartWith(twelveZips));
	}

	@Test
	@DisplayName("a user whose plugins are all loaded gets no notice and no file")
	void tell_nothingRefused_writesNothing()
	{
		assertEquals(List.of(), namedAtAStartWith(report(loaded("signed.zip"))));

		assertFalse(memo().exists());
	}

	@Test
	@DisplayName("the memo is not written again when nothing changed")
	void tell_theSameAgain_leavesTheFileAlone() throws Exception
	{
		PluginStartReport report = report(refused("old.zip"));
		namedAtAStartWith(report);
		String before = Files.readString(memo().toPath()) + "\n";
		Files.writeString(memo().toPath(), before);

		namedAtAStartWith(report);

		assertEquals(before, Files.readString(memo().toPath()));
	}

	@ParameterizedTest(name = "[{0}]")
	@ValueSource(strings = { "", "{", "[]", "{}", "{\"refused\":null}",
			"{\"refused\":{\"old.zip\":null}}" })
	@DisplayName("a memo that holds nothing readable counts as nothing told")
	void tell_unreadableMemo_tellsAgain(final String content) throws Exception
	{
		Files.writeString(memo().toPath(), content, StandardCharsets.UTF_8);
		PluginStartReport report = report(refused("old.zip"));

		assertEquals(List.of("old.zip"), namedAtAStartWith(report));
		assertEquals(List.of(), namedAtAStartWith(report), "and is written anew");
	}

	@Test
	@DisplayName("a memo that cannot be written ends no start, the user is told again")
	void tell_noDirectoryToWriteTo_isNoError() throws Exception
	{
		configurationDirectory = new File(configurationDirectory, "a-file");
		Files.writeString(configurationDirectory.toPath(), "");
		PluginStartReport report = report(refused("old.zip"));

		assertEquals(List.of("old.zip"), namedAtAStartWith(report));
		assertEquals(List.of("old.zip"), namedAtAStartWith(report));
	}

	@Test
	@DisplayName("the memo names each zip with its SHA-256")
	void tell_refusedZip_writesNameAndContent() throws Exception
	{
		namedAtAStartWith(report(refused("old.zip")));

		String json = Files.readString(memo().toPath(), StandardCharsets.UTF_8);
		assertTrue(json.contains("\"old.zip\"") && json.contains("\"" + CONTENT + "\""), json);
	}

	/** The names the notice of one start gives, which the user closes; none without a notice */
	private List<String> namedAtAStartWith(final PluginStartReport report)
	{
		List<String> named = new ArrayList<>();
		PluginStartNotice.tell(report, configurationDirectory, text -> {
			text.lines().filter(line -> line.matches("[a-z0-9]+(\\.zip)?: .*"))
				.map(line -> line.substring(0, line.indexOf(':'))).forEach(named::add);
			return true;
		});
		return named;
	}

	private File memo()
	{
		return new File(configurationDirectory, ToldPluginRefusals.JSON_FILENAME);
	}

	private static ZipStatus refused(final String name)
	{
		return refused(name, CONTENT);
	}

	private static ZipStatus refused(final String name, final String sha256)
	{
		return new ZipStatus(Path.of("plugins", name), Standing.NOT_LOADED,
			Reason.NO_SIGNATURE_FILE, "", sha256, "");
	}

	private static ZipStatus withoutChecksum(final String name, final Reason reason)
	{
		return new ZipStatus(Path.of("plugins", name), Standing.NOT_LOADED, reason, "", "", "");
	}

	private static ZipStatus loaded(final String name)
	{
		return new ZipStatus(Path.of("plugins", name), Standing.SIGNED, Reason.NONE, "", CONTENT,
			"key");
	}

	private static PluginStartReport report(final ZipStatus... zips)
	{
		return new PluginStartReport(Arrays.asList(zips), List.of(), List.of());
	}

	private static PluginStartReport withFolder(final PluginStartReport report, final String name)
	{
		return new PluginStartReport(report.zips(), List.of(), List.of(Path.of("plugins", name)));
	}
}
