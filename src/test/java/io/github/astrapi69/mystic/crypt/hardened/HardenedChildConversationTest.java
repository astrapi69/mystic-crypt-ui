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
package io.github.astrapi69.mystic.crypt.hardened;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.hardened.ChildAnswer.Outcome;

/**
 * The parent's half of what runs in the hardened child (mystic-crypt-ui#1447): what it gives the
 * child and when, what it overwrites, and that it leaves no child behind. The child plays a script
 * here, so what the parent does with a child that lacks a protection or never ends can be seen
 */
class HardenedChildConversationTest
{

	/** A write shorter than this stays in the buffer of the JDK's stream, where no one wipes it */
	private static final int SMALLEST_WRITE = 8192;

	@TempDir
	Path directory;

	/** The work directory the parent made for the child */
	private Path workDirectory;

	/** The command this test's child is asked to run; no file of these names is there */
	private ChildTask task()
	{
		return new ChildTask(
			List.of("sign-openpgp", "--in", directory.resolve("notes.txt").toString(),
				"--secret-key", directory.resolve("key-secret.asc").toString(), "--key",
				"0123456789ABCDEF0123456789ABCDEF01234567", "--signature",
				directory.resolve("notes.txt.asc").toString(), "--passphrase-stdin"),
			Duration.ofMinutes(2));
	}

	private ChildAnswer run(final char[] passphrase, final Process child) throws IOException
	{
		return HardenedChild.run(task(), List.of(passphrase), (task, madeForTheChild) -> {
			workDirectory = madeForTheChild;
			return child;
		});
	}

	@Test
	void aChildThatHoldsEveryProtectionIsGivenThePassphraseOnlyAfterItsReport() throws IOException
	{
		ScriptedChild child = ScriptedChild.that(ScriptedChild.PROTECTED, "signed: notes.txt", 0);

		ChildAnswer answer = run(TestPasswords.throwawayChars(), child);

		assertEquals(Outcome.DONE, answer.outcome(), answer.toString());
		assertEquals("signed: notes.txt", answer.detail());
		assertEquals(0, child.givenWhenTheFirstLineWasRead(),
			"bytes given to the child before its report was read");
		assertTrue(child.given().length > 0, "the child was given the passphrase");
	}

	static Stream<Hardening> aRequiredProtectionIsMissing()
	{
		return Stream.of(new Hardening(false, true, true, true, true, true, true, 0),
			new Hardening(true, false, true, true, true, true, true, 0),
			new Hardening(true, true, false, true, true, true, true, 0),
			new Hardening(true, true, true, true, false, true, true, 0),
			new Hardening(true, true, true, true, true, false, true, 0));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("aRequiredProtectionIsMissing")
	void aChildThatLacksARequiredProtectionIsGivenNothing(final Hardening reported)
		throws IOException
	{
		ScriptedChild child = ScriptedChild.that(reported.toReportLine(), "", 0)
			.thatNeverEndsByItself();
		char[] passphrase = TestPasswords.throwawayChars();

		ChildAnswer answer = run(passphrase, child);

		assertEquals(Outcome.NOT_HARDENED, answer.outcome(), answer.toString());
		assertEquals(reported.missingProtection(), Optional.of(answer.detail()));
		assertEquals(0, child.given().length, "bytes given to the child");
		assertTrue(child.wasEnded(), "the child was ended");
		assertArrayEquals(new char[passphrase.length], passphrase);
	}

	@ParameterizedTest(name = "first line \"{0}\"")
	@ValueSource(strings = { "", "signed: notes.txt", "hardening: attach-disabled=true" })
	void aChildWhoseFirstLineIsNoReportIsGivenNothing(final String firstLine) throws IOException
	{
		ScriptedChild child = ScriptedChild.that(firstLine, "", 0).thatNeverEndsByItself();
		char[] passphrase = TestPasswords.throwawayChars();

		ChildAnswer answer = run(passphrase, child);

		assertEquals(Outcome.FAILED, answer.outcome(), answer.toString());
		assertEquals(Optional.empty(), answer.hardening());
		assertTrue(answer.detail().contains("did not report its protection"), answer.toString());
		assertEquals(0, child.given().length, "bytes given to the child");
		assertTrue(child.wasEnded(), "the child was ended");
		assertArrayEquals(new char[passphrase.length], passphrase);
	}

	/**
	 * Three characters that take one, two and three bytes, none of them, enough of them for a line
	 * that is longer than the smallest write, and a line that leaves no byte of its array free
	 */
	@ParameterizedTest(name = "{1} times \"{0}\"")
	@CsvSource({ "k\u00fc\u20ac, 0", "k\u00fc\u20ac, 1", "k\u00fc\u20ac, 2000", "\u20ac, 2731" })
	void thePassphraseIsOneUtf8LineInAWriteThatNoBufferKeeps(final String characters,
		final int times) throws IOException
	{
		String passphrase = characters.repeat(times);
		byte[] line = (passphrase + "\n").getBytes(StandardCharsets.UTF_8);
		ScriptedChild child = ScriptedChild.that(ScriptedChild.PROTECTED, "signed: notes.txt", 0);

		ChildAnswer answer = run(passphrase.toCharArray(), child);

		assertEquals(Outcome.DONE, answer.outcome(), answer.toString());
		assertArrayEquals(line, Arrays.copyOf(child.given(), line.length));
		assertArrayEquals(new byte[child.given().length - line.length],
			Arrays.copyOfRange(child.given(), line.length, child.given().length),
			"zeros only after the line");
		assertEquals(1, child.givenArrays().size(), "one write");
		assertTrue(child.given().length >= SMALLEST_WRITE,
			child.given().length + " bytes are few enough for the stream's buffer");
		assertTrue(child.inputClosed(), "the child's standard input was closed");
	}

	/**
	 * A command that writes a protected copy reads the passphrase of the copy as its second line
	 */
	@Test
	void twoPassphrasesAreTwoLinesInOneWriteAndBothAreOverwritten() throws IOException
	{
		String opening = TestPasswords.throwaway();
		String ofTheCopy = TestPasswords.throwaway();
		char[] openingTyped = opening.toCharArray();
		char[] ofTheCopyTyped = ofTheCopy.toCharArray();
		byte[] lines = (opening + "\n" + ofTheCopy + "\n").getBytes(StandardCharsets.UTF_8);
		ScriptedChild child = ScriptedChild.that(ScriptedChild.PROTECTED, "copied: key.asc", 0);

		ChildAnswer answer = HardenedChild.run(task(), List.of(openingTyped, ofTheCopyTyped),
			(task, madeForTheChild) -> child);

		assertEquals(Outcome.DONE, answer.outcome(), answer.toString());
		assertArrayEquals(lines, Arrays.copyOf(child.given(), lines.length));
		assertArrayEquals(new byte[child.given().length - lines.length],
			Arrays.copyOfRange(child.given(), lines.length, child.given().length),
			"zeros only after the lines");
		assertEquals(1, child.givenArrays().size(), "one write");
		assertArrayEquals(new char[openingTyped.length], openingTyped);
		assertArrayEquals(new char[ofTheCopyTyped.length], ofTheCopyTyped);
	}

	@Test
	void aLineBreakInTheSecondPassphraseIsRefusedBeforeAChildIsStarted() throws IOException
	{
		AtomicInteger started = new AtomicInteger();
		char[] opening = TestPasswords.throwawayChars();
		char[] ofTheCopy = TestPasswords.throwawayChars();
		ofTheCopy[ofTheCopy.length - 1] = '\n';

		ChildAnswer answer = HardenedChild.run(task(), List.of(opening, ofTheCopy),
			(task, madeForTheChild) -> {
				started.incrementAndGet();
				return ScriptedChild.that(ScriptedChild.PROTECTED, "copied: key.asc", 0);
			});

		assertEquals(Outcome.FAILED, answer.outcome(), answer.toString());
		assertTrue(answer.detail().contains("contains a line break"), answer.toString());
		assertEquals(0, started.get(), "children started");
		assertArrayEquals(new char[opening.length], opening);
		assertArrayEquals(new char[ofTheCopy.length], ofTheCopy);
	}

	/** The child reads one line, so the rest would be left out without a word */
	@ParameterizedTest(name = "the line break is character {0}")
	@ValueSource(ints = { '\n', '\r' })
	void aPassphraseWithALineBreakIsRefusedBeforeAChildIsStarted(final int lineBreak)
		throws IOException
	{
		AtomicInteger started = new AtomicInteger();
		char[] passphrase = TestPasswords.throwawayChars();
		passphrase[passphrase.length / 2] = (char)lineBreak;

		ChildAnswer answer = HardenedChild.run(task(), List.of(passphrase),
			(task, madeForTheChild) -> {
				started.incrementAndGet();
				return ScriptedChild.that(ScriptedChild.PROTECTED, "signed: notes.txt", 0);
			});

		assertEquals(Outcome.FAILED, answer.outcome(), answer.toString());
		assertTrue(answer.detail().contains("contains a line break"), answer.toString());
		assertEquals(0, started.get(), "children started");
		assertArrayEquals(new char[passphrase.length], passphrase);
	}

	/**
	 * Half of a surrogate pair has no UTF-8 bytes, and what comes before it is not the passphrase
	 */
	@Test
	void aPassphraseThatHasNoUtf8BytesIsNotSentInPart()
	{
		ScriptedChild child = ScriptedChild.that(ScriptedChild.PROTECTED, "signed: notes.txt", 0);
		char[] passphrase = TestPasswords.throwawayChars();
		passphrase[passphrase.length / 2] = Character.MIN_LOW_SURROGATE;

		assertThrows(CharacterCodingException.class, () -> run(passphrase, child));

		assertEquals(0, child.given().length, "bytes given to the child");
		assertTrue(child.wasEnded(), "the child was ended");
		assertArrayEquals(new char[passphrase.length], passphrase);
	}

	@Test
	void whatWasGivenToTheChildIsOverwrittenWithZeros() throws IOException
	{
		ScriptedChild child = ScriptedChild.that(ScriptedChild.PROTECTED, "signed: notes.txt", 0);
		char[] passphrase = TestPasswords.throwawayChars();

		run(passphrase, child);

		assertArrayEquals(new char[passphrase.length], passphrase);
		byte[] given = child.givenArrays().getFirst();
		assertArrayEquals(new byte[given.length], given, "the array the passphrase was sent in");
	}

	@Test
	void whatWasMeantForAChildThatTakesNoInputIsOverwrittenWithZeros()
	{
		IOException broken = new IOException("Broken pipe");
		ScriptedChild child = ScriptedChild.that(ScriptedChild.PROTECTED, "", 0)
			.thatNeverEndsByItself().thatRefusesInput(broken);
		char[] passphrase = TestPasswords.throwawayChars();

		assertSame(broken, assertThrows(IOException.class, () -> run(passphrase, child)));

		assertArrayEquals(new char[passphrase.length], passphrase);
		byte[] given = child.givenArrays().getFirst();
		assertArrayEquals(new byte[given.length], given, "the array the passphrase was sent in");
		assertTrue(child.wasEnded(), "the child was ended");
	}

	/**
	 * A child that finds the file or the key missing ends without reading its input. Whether the
	 * parent then writes into a closed pipe depends on the platform and on who is faster
	 */
	@ParameterizedTest(name = "exit code {0} is {1}")
	@CsvSource({ "1, REFUSED", "2, FAILED" })
	void aChildThatEndsBeforeItTakesThePassphraseSaysWhy(final int exitCode, final Outcome expected)
		throws IOException
	{
		ScriptedChild child = ScriptedChild.that(ScriptedChild.PROTECTED, "", exitCode)
			.thatRefusesInput(new IOException("The pipe has been ended"));
		char[] passphrase = TestPasswords.throwawayChars();

		ChildAnswer answer = HardenedChild.run(task(), List.of(passphrase),
			(task, madeForTheChild) -> {
				Files.writeString(madeForTheChild.resolve(HardenedChildCommand.ERROR_OUTPUT),
					"notes.txt is not a file\n", StandardCharsets.UTF_8);
				return child;
			});

		assertEquals(expected, answer.outcome(), answer.toString());
		assertEquals("notes.txt is not a file", answer.detail());
		assertArrayEquals(new char[passphrase.length], passphrase);
		byte[] given = child.givenArrays().getFirst();
		assertArrayEquals(new byte[given.length], given, "the array the passphrase was sent in");
	}

	@Test
	void aSignatureWrittenWithoutThePassphraseIsReported() throws IOException
	{
		ScriptedChild child = ScriptedChild.that(ScriptedChild.PROTECTED, "signed: notes.txt", 0)
			.thatRefusesInput(new IOException("Broken pipe"));

		ChildAnswer answer = run(TestPasswords.throwawayChars(), child);

		assertEquals(Outcome.DONE, answer.outcome(), answer.toString());
		assertEquals("signed: notes.txt", answer.detail());
	}

	@Test
	void aChildThatDoesNotEndInTimeIsEndedAndItsWorkDirectoryDeleted() throws IOException
	{
		ScriptedChild child = ScriptedChild.that(ScriptedChild.PROTECTED, "", 0)
			.thatNeverEndsByItself();

		ChildAnswer answer = run(TestPasswords.throwawayChars(), child);

		assertEquals(Outcome.FAILED, answer.outcome(), answer.toString());
		assertTrue(answer.detail().contains("did not end within"), answer.toString());
		assertTrue(child.wasEnded(), "the child was ended");
		assertFalse(Files.exists(workDirectory), workDirectory + " is still there");
	}

	@Test
	void theReasonOfAKeyThatCannotSignIsWhatTheChildWroteToItsErrorOutput() throws IOException
	{
		ScriptedChild child = ScriptedChild.that(ScriptedChild.PROTECTED, "", 1);

		ChildAnswer answer = HardenedChild.run(task(), List.of(TestPasswords.throwawayChars()),
			(task, madeForTheChild) -> {
				Files.writeString(madeForTheChild.resolve(HardenedChildCommand.ERROR_OUTPUT),
					"the key has expired\n", StandardCharsets.UTF_8);
				return child;
			});

		assertEquals(Outcome.REFUSED, answer.outcome(), answer.toString());
		assertEquals("the key has expired", answer.detail());
	}

	/** A byte that no UTF-8 text holds, as a library that writes in another encoding leaves it */
	private static byte[] withAByteThatIsNoUtf8(final String text)
	{
		byte[] bytes = (text + "?").getBytes(StandardCharsets.US_ASCII);
		bytes[bytes.length - 1] = (byte)0xE9;
		return bytes;
	}

	@Test
	void aWrittenSignatureIsReportedWhateverTheChildWroteToItsErrorOutput() throws IOException
	{
		ScriptedChild child = ScriptedChild.that(ScriptedChild.PROTECTED, "signed: notes.txt", 0);

		ChildAnswer answer = HardenedChild.run(task(), List.of(TestPasswords.throwawayChars()),
			(task, madeForTheChild) -> {
				Files.write(madeForTheChild.resolve(HardenedChildCommand.ERROR_OUTPUT),
					withAByteThatIsNoUtf8("a warning of the JVM"));
				return child;
			});

		assertEquals(Outcome.DONE, answer.outcome(), answer.toString());
		assertEquals("signed: notes.txt", answer.detail());
	}

	static Stream<Arguments> errorOutputs()
	{
		return Stream.of(
			Arguments.of("a remark of the command", "warning: other accounts can read the key\n",
				List.of("other accounts can read the key")),
			Arguments.of("two remarks between lines of the JVM",
				"WARNING: a line of the JVM\nwarning: the first\na warning: no remark\n"
					+ "warning: the second\n",
				List.of("the first", "the second")),
			Arguments.of("nothing", "", List.of()));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("errorOutputs")
	void theRemarksOfACommandThatDidItsWorkAreInTheAnswer(final String description,
		final String errorOutput, final List<String> remarks) throws IOException
	{
		ScriptedChild child = ScriptedChild.that(ScriptedChild.PROTECTED, "made: key.asc", 0);

		ChildAnswer answer = HardenedChild.run(task(), List.of(TestPasswords.throwawayChars()),
			(task, madeForTheChild) -> {
				Files.writeString(madeForTheChild.resolve(HardenedChildCommand.ERROR_OUTPUT),
					errorOutput, StandardCharsets.UTF_8);
				return child;
			});

		assertEquals(new ChildAnswer(Outcome.DONE, "made: key.asc",
			Hardening.parse(ScriptedChild.PROTECTED), remarks), answer);
	}

	@Test
	void aReasonThatIsNotUtf8IsShownWithWhatCanBeRead() throws IOException
	{
		ScriptedChild child = ScriptedChild.that(ScriptedChild.PROTECTED, "", 1);

		ChildAnswer answer = HardenedChild.run(task(), List.of(TestPasswords.throwawayChars()),
			(task, madeForTheChild) -> {
				Files.write(madeForTheChild.resolve(HardenedChildCommand.ERROR_OUTPUT),
					withAByteThatIsNoUtf8("the key has expired"));
				return child;
			});

		assertEquals(Outcome.REFUSED, answer.outcome(), answer.toString());
		assertTrue(answer.detail().startsWith("the key has expired"), answer.toString());
	}

	/** The work directory is gone already, which is one way in which deleting it fails */
	@Test
	void aWrittenSignatureIsReportedWhenTheWorkDirectoryCannotBeDeleted() throws IOException
	{
		ScriptedChild child = ScriptedChild.that(ScriptedChild.PROTECTED, "signed: notes.txt", 0);

		ChildAnswer answer = HardenedChild.run(task(), List.of(TestPasswords.throwawayChars()),
			(task, madeForTheChild) -> {
				Files.delete(madeForTheChild);
				return child;
			});

		assertEquals(Outcome.DONE, answer.outcome(), answer.toString());
	}

	@Test
	void theChildIsGivenTheTimeOfItsTask() throws IOException
	{
		ScriptedChild child = ScriptedChild.that(ScriptedChild.PROTECTED, "signed", 0);

		run(TestPasswords.throwawayChars(), child);

		assertEquals(task().limit(), child.waitedFor());
	}

	@Test
	void anAnswerWithoutAReasonNamesTheCommandAndItsExitCode() throws IOException
	{
		ChildTask withASubcommand = new ChildTask(
			List.of("release-key", "add-subkey", "--passphrase-stdin"), Duration.ofMinutes(2));

		ChildAnswer answer = HardenedChild.run(withASubcommand,
			List.of(TestPasswords.throwawayChars()),
			(task, madeForTheChild) -> ScriptedChild.that(ScriptedChild.PROTECTED, "", 7));

		assertEquals(Outcome.FAILED, answer.outcome(), answer.toString());
		assertEquals("release-key add-subkey ended with exit code 7 and gave no reason",
			answer.detail());
	}

	@Test
	void anInterruptWhileTheChildIsSilentEndsTheChildAndTheTask() throws InterruptedException
	{
		ScriptedChild child = ScriptedChild.thatHangsBeforeItsReport();
		AtomicReference<IOException> thrown = new AtomicReference<>();
		AtomicBoolean stillInterrupted = new AtomicBoolean();
		Thread running = Thread.ofPlatform().daemon().start(() -> {
			thrown.set(
				assertThrows(IOException.class, () -> run(TestPasswords.throwawayChars(), child)));
			stillInterrupted.set(Thread.currentThread().isInterrupted());
		});

		child.awaitTheFirstRead();
		running.interrupt();
		running.join(Duration.ofSeconds(20));
		boolean taskEnded = !running.isAlive();
		child.destroy();

		assertTrue(taskEnded, "the task still waits for the child it should have ended");
		assertInstanceOf(InterruptedIOException.class, thrown.get());
		assertTrue(stillInterrupted.get(), "whoever interrupted the thread is still heard");
	}
}
