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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.gen.tree.TreeIdNode;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.vault.content.MappedDocument;
import io.github.astrapi69.mystic.crypt.vault.content.MappingContext;
import io.github.astrapi69.mystic.crypt.vault.content.VaultContentLimits;
import io.github.astrapi69.mystic.crypt.vault.content.VaultContentMapper;
import io.github.astrapi69.mystic.crypt.vault.content.VaultContentWriter;
import io.github.astrapi69.mystic.crypt.vault.content.VaultEntry;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * The measurement over the checked-in vaults of 7.2 and 7.3, one of each way of signing in (a
 * password, a key file, both), opened through the application's own reader methods, and the
 * refusals of the command. The numbers are those of the fixtures' own entries
 * ({@code src/testSupport/resources/compat/vaults/README.md}): two groups, two entries, one
 * attachment of 18 bytes, one custom field, and the longest string, the password of the second
 * entry, 27 characters long.
 */
class VaultLimitsCommandTest
{

	private static final Instant MIGRATION = Instant.parse("2026-12-17T10:00:00.123Z");

	/**
	 * Everything the fixtures hold, which no output may carry: the entries, the groups, the
	 * attachment, the custom field and the passwords of the fixtures
	 */
	private static final List<String> FIXTURE_STRINGS = List.of("the bank", "the mail",
		"account holder", "written by the release", "bank.example.org", "umlauts", "codes.txt",
		"recovery", "TOTP", "JBSWY3DPEHPK3PXP", "mykeys", "root",
		TestPasswords.VAULTS_OF_7X_FIXTURE, TestPasswords.VAULTS_OF_EVERY_VARIANT_FIXTURE,
		TestPasswords.VAULT_OF_8_14_FIXTURE);

	private record Fixture(String file, String password, boolean keyFile) {
	}

	static Stream<Arguments> signInVariants()
	{
		String sevenX = TestPasswords.VAULTS_OF_7X_FIXTURE;
		String both = TestPasswords.VAULTS_OF_EVERY_VARIANT_FIXTURE;
		return Stream.of(
			Arguments.of("7.2 with a master password",
				new Fixture("vault-7.2.mcrdb", sevenX, false)),
			Arguments.of("7.3 with a master password",
				new Fixture("vault-7.3.mcrdb", sevenX, false)),
			Arguments.of("7.2 with a key file alone",
				new Fixture("vault-7.2-key-file.mcrdb", "", true)),
			Arguments.of("7.3 with a key file alone",
				new Fixture("vault-7.3-key-file.mcrdb", "", true)),
			Arguments.of("7.2 with a master password and a key file",
				new Fixture("vault-7.2-password-and-key-file.mcrdb", both, true)),
			Arguments.of("7.3 with a master password and a key file",
				new Fixture("vault-7.3-password-and-key-file.mcrdb", both, true)));
	}

	private static File copy(final String resource, final File target) throws IOException
	{
		try (InputStream in = VaultLimitsCommandTest.class.getResourceAsStream(resource))
		{
			assertNotNull(in, resource + " is on the class path");
			Files.copy(in, target.toPath());
		}
		return target;
	}

	private static File vaultOf(final Fixture fixture, final File directory) throws IOException
	{
		return copy("/compat/vaults/" + fixture.file(), new File(directory, fixture.file()));
	}

	private static String[] argumentsOf(final Fixture fixture, final File vault,
		final File directory) throws IOException
	{
		return fixture.keyFile()
			? new String[] { vault.getPath(),
					copy("/pem/private.pem", new File(directory, "private.pem")).getPath() }
			: new String[] { vault.getPath() };
	}

	private static MappingContext context()
	{
		AtomicLong counter = new AtomicLong();
		return new MappingContext(MIGRATION, () -> new UUID(9L, counter.incrementAndGet()));
	}

	private static ApplicationModelBean open(final Fixture fixture, final File directory)
		throws Exception
	{
		String[] arguments = argumentsOf(fixture, vaultOf(fixture, directory), directory);
		return VaultOpening.open(new File(arguments[0]), fixture.password().toCharArray(),
			arguments.length == 2 ? new File(arguments[1]) : null);
	}

	private static String text(final ByteArrayOutputStream stream)
	{
		return stream.toString(StandardCharsets.UTF_8);
	}

	/** The columns of the row that starts with the label: measured, starting value, share. */
	private static List<String> row(final String output, final String label)
	{
		String line = output.lines().filter(each -> each.startsWith(label)).findFirst()
			.orElseThrow(() -> new AssertionError(label + " is not in " + output));
		return List.of(line.substring(label.length()).trim().split("\\s+"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("signInVariants")
	@DisplayName("execute opens a vault of every way of signing in and prints its numbers next to the starting values")
	void execute_aVaultOfEverySignInVariant_printsItsMeasurement(final String variant,
		final Fixture fixture, @TempDir final File directory) throws IOException
	{
		File vault = vaultOf(fixture, directory);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ByteArrayOutputStream err = new ByteArrayOutputStream();

		int exit = VaultLimitsCommand.execute(argumentsOf(fixture, vault, directory),
			text -> fixture.password().toCharArray(), new PrintStream(out), new PrintStream(err));

		String printed = text(out);
		assertEquals(VaultLimitsCommand.MEASURED, exit, variant + ": " + text(err));
		assertEquals("", text(err));
		assertEquals(List.of("2", "200000"), row(printed, "groups (maxGroups)").subList(0, 2));
		assertEquals(List.of("2", "200000"), row(printed, "entries (maxEntries)").subList(0, 2));
		assertEquals(List.of("0", "200000"),
			row(printed, "tombstones (maxTombstones)").subList(0, 2));
		assertEquals(List.of("0", "256"),
			row(printed, "approved plugins (maxApprovedPlugins)").subList(0, 2));
		assertEquals(List.of("0", "100"),
			row(printed, "history versions of one entry (maxHistoryVersions)").subList(0, 2));
		assertEquals(List.of("1", "1000"),
			row(printed, "custom fields of one entry (maxCustomFields)").subList(0, 2));
		assertEquals(List.of("1", "1000"),
			row(printed, "attachment ids of one entry (maxAttachmentIds)").subList(0, 2));
		assertEquals(List.of("18", "268435456"),
			row(printed, "largest attachment, bytes (maxAttachmentBytes)").subList(0, 2));
		assertEquals(List.of("18", "1073741824"),
			row(printed, "all attachments, bytes (maxTotalAttachmentBytes)").subList(0, 2));
		assertEquals(List.of("27", "16777216"),
			row(printed, "longest string, characters (maxStringLength)").subList(0, 2));
		assertTrue(printed.contains("the member kind: entries[].password"), printed);
		assertTrue(
			Long.parseLong(row(printed, "JSON document, bytes (maxDocumentBytes)").getFirst()) > 0,
			printed);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("signInVariants")
	@DisplayName("execute prints no title, name, value, password or path of the vault, on the output or on the error stream")
	void execute_aVault_printsNothingItHolds(final String variant, final Fixture fixture,
		@TempDir final File directory) throws IOException
	{
		File vault = vaultOf(fixture, directory);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ByteArrayOutputStream err = new ByteArrayOutputStream();

		VaultLimitsCommand.execute(argumentsOf(fixture, vault, directory),
			text -> fixture.password().toCharArray(), new PrintStream(out), new PrintStream(err));

		String everything = text(out) + text(err);
		assertFalse(everything.isBlank(), "something was printed");
		for (String held : FIXTURE_STRINGS)
		{
			assertFalse(everything.contains(held), variant + " printed " + held.length()
				+ " characters of the vault or of its password");
		}
		assertFalse(everything.contains(directory.getName()), variant + " printed a path");
		assertFalse(everything.contains(fixture.file()), variant + " printed the file name");
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("signInVariants")
	@DisplayName("the measured document bytes are the length of the canonical JSON the writer gives for the same document")
	void measureAndWipe_aMappedVault_countsTheCanonicalJson(final String variant,
		final Fixture fixture, @TempDir final File directory) throws Exception
	{
		MappedDocument mapped = VaultContentMapper.toDocument(open(fixture, directory), context());
		int expected = VaultContentWriter.toCanonicalUtf8(mapped.document(),
			VaultContentLimits.STARTING_VALUES).length;

		VaultLimitsMeasurement measured = VaultLimitsMeasurer.measureAndWipe(mapped);

		assertEquals(expected, measured.documentBytes(), variant);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("signInVariants")
	@DisplayName("measureAndWipe overwrites the characters of every entry and every attachment it measured")
	void measureAndWipe_aMappedVault_zeroFillsWhatItMeasured(final String variant,
		final Fixture fixture, @TempDir final File directory) throws Exception
	{
		MappedDocument mapped = VaultContentMapper.toDocument(open(fixture, directory), context());
		List<char[]> characters = new ArrayList<>();
		for (VaultEntry entry : mapped.document().entries())
		{
			characters.addAll(Stream.of(entry.content().title(), entry.content().password())
				.filter(each -> each != null).toList());
		}
		List<byte[]> attachments = new ArrayList<>(mapped.blobs().values());
		assertTrue(characters.stream().anyMatch(VaultLimitsCommandTest::hasContent),
			variant + ": there is something to overwrite");
		assertTrue(attachments.stream().anyMatch(blob -> blob.length > 0), variant);

		VaultLimitsMeasurer.measureAndWipe(mapped);

		for (char[] wiped : characters)
		{
			assertArrayEquals(new char[wiped.length], wiped, variant + ": a character member");
		}
		for (byte[] wiped : attachments)
		{
			assertArrayEquals(new byte[wiped.length], wiped, variant + ": an attachment");
		}
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("signInVariants")
	@DisplayName("measure overwrites the secrets of the opened model and empties it")
	void measure_anOpenedModel_wipesTheModel(final String variant, final Fixture fixture,
		@TempDir final File directory) throws Exception
	{
		ApplicationModelBean model = open(fixture, directory);
		List<char[]> passwords = new ArrayList<>();
		model.getRootTreeAsMap().values().forEach(node -> {
			if (node.getValue().getDefaultContent()instanceof List<?> beans)
			{
				beans.forEach(
					bean -> passwords.add(((MysticCryptEntryModelBean)bean).getPassword()));
			}
		});
		assertTrue(passwords.stream().anyMatch(VaultLimitsCommandTest::hasContent), variant);

		int exit = VaultLimitsCommand.measure(model, context(),
			new PrintStream(new ByteArrayOutputStream()),
			new PrintStream(new ByteArrayOutputStream()));

		assertEquals(VaultLimitsCommand.MEASURED, exit, variant);
		for (char[] wiped : passwords)
		{
			assertArrayEquals(new char[wiped.length], wiped, variant + ": a password of the model");
		}
		assertNull(model.getRootTreeAsMap(), variant);
	}

	@Test
	@DisplayName("execute overwrites the password it was given, and leaves the vault and a backup beside it as they were")
	void execute_aVault_overwritesThePasswordAndWritesNothing(@TempDir final File directory)
		throws IOException
	{
		Fixture fixture = new Fixture("vault-7.3.mcrdb", TestPasswords.VAULTS_OF_7X_FIXTURE, false);
		File vault = vaultOf(fixture, directory);
		File backup = new File(directory, vault.getName() + ".bak");
		Files.write(backup.toPath(), new byte[] { 1, 2, 3 });
		byte[] vaultBefore = Files.readAllBytes(vault.toPath());
		char[] given = fixture.password().toCharArray();

		int exit = VaultLimitsCommand.execute(new String[] { vault.getPath() }, text -> given,
			new PrintStream(new ByteArrayOutputStream()),
			new PrintStream(new ByteArrayOutputStream()));

		assertEquals(VaultLimitsCommand.MEASURED, exit);
		assertArrayEquals(new char[given.length], given);
		assertArrayEquals(vaultBefore, Files.readAllBytes(vault.toPath()));
		assertArrayEquals(new byte[] { 1, 2, 3 }, Files.readAllBytes(backup.toPath()),
			"the backup of a save is not discarded by a measurement");
		assertEquals(List.of(backup.getName(), vault.getName()).stream().sorted().toList(),
			Stream.of(directory.list()).sorted().toList(), "no file was written or removed");
	}

	@Test
	@DisplayName("a vault of 8 and later, with the fixture writer's dateTimesOfModification, is reported as refused by its kind, without a name of the vault")
	void execute_aVaultTheMapperRefuses_namesTheKindAndExitsNonZero(@TempDir final File directory)
		throws IOException
	{
		Fixture fixture = new Fixture("vault-8.14.mcrdb", TestPasswords.VAULT_OF_8_14_FIXTURE,
			false);
		File vault = vaultOf(fixture, directory);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ByteArrayOutputStream err = new ByteArrayOutputStream();

		int exit = VaultLimitsCommand.execute(new String[] { vault.getPath() },
			text -> fixture.password().toCharArray(), new PrintStream(out), new PrintStream(err));

		assertEquals(VaultLimitsCommand.REFUSED, exit);
		assertEquals("", text(out));
		assertTrue(
			text(err).startsWith(
				"the mapper refused the vault: an entry holds " + "dateTimesOfModification"),
			text(err));
		for (String held : FIXTURE_STRINGS)
		{
			assertFalse(text(err).contains(held),
				"the refusal printed " + held.length() + " characters");
		}
	}

	@Test
	@DisplayName("a wrong password is reported by the types of the failure, never by its message or the password")
	void execute_aWrongPassword_namesTheTypesAndExitsNonZero(@TempDir final File directory)
		throws IOException
	{
		File vault = vaultOf(new Fixture("vault-7.2.mcrdb", "", false), directory);
		String wrong = TestPasswords.throwaway();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ByteArrayOutputStream err = new ByteArrayOutputStream();

		int exit = VaultLimitsCommand.execute(new String[] { vault.getPath() },
			text -> wrong.toCharArray(), new PrintStream(out), new PrintStream(err));

		assertEquals(VaultLimitsCommand.FAILED, exit);
		assertEquals("", text(out));
		assertTrue(text(err).matches(
			"the vault could not be opened: \\w+( <- \\w+)* \\(the messages are not printed: they can name text of the vault\\)\\R"),
			text(err));
		assertFalse(text(err).contains(wrong));
	}

	static Stream<Arguments> vaultsOpenedWithOtherFactors()
	{
		String both = TestPasswords.VAULTS_OF_EVERY_VARIANT_FIXTURE;
		return Stream.of(
			Arguments.of("a vault of both, the password alone",
				new Fixture("vault-7.2-password-and-key-file.mcrdb", both, false),
				"the vault needs its key file as well; it is opened with KEYFILE=<file>"),
			Arguments.of("a vault of both, the key file alone",
				new Fixture("vault-7.2-password-and-key-file.mcrdb", "", true),
				"the vault needs its master password as well; it is asked for at the prompt"),
			Arguments.of("a vault of the key file alone, a password as well",
				new Fixture("vault-7.2-key-file.mcrdb", both, true),
				"the vault opens with its key file alone; the password at the prompt stays empty"),
			Arguments.of("a vault of the password alone, a key file as well",
				new Fixture("vault-8.14.mcrdb", TestPasswords.VAULT_OF_8_14_FIXTURE, true),
				"the vault opens with its master password alone, without KEYFILE"));
	}

	@ParameterizedTest(name = "{0}: the types and one fixed hint")
	@MethodSource("vaultsOpenedWithOtherFactors")
	@DisplayName("a vault opened with a factor too many or too few is reported by its types and one fixed hint")
	void execute_aVaultWithOtherFactors_namesTheTypesAndTheHint(final String name,
		final Fixture fixture, final String hint, @TempDir final File directory) throws IOException
	{
		File vault = vaultOf(fixture, directory);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ByteArrayOutputStream err = new ByteArrayOutputStream();

		int exit = VaultLimitsCommand.execute(argumentsOf(fixture, vault, directory),
			text -> fixture.password().toCharArray(), new PrintStream(out), new PrintStream(err));

		assertEquals(VaultLimitsCommand.FAILED, exit);
		assertEquals("", text(out));
		assertTrue(text(err).matches(
			"the vault could not be opened: \\w+( <- \\w+)* \\(the messages are not printed: they can name text of the vault\\)\\R"
				+ "\\Q" + hint + "\\E\\R"),
			text(err));
		assertFalse(!fixture.password().isEmpty() && text(err).contains(fixture.password()));
	}

	@Test
	@DisplayName("execute refuses without a terminal and asks nothing, reads no argument, variable or pipe instead")
	void execute_withoutATerminal_refusesAndDoesNotOpenTheVault(@TempDir final File directory)
		throws IOException
	{
		File vault = vaultOf(new Fixture("vault-7.2.mcrdb", "", false), directory);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ByteArrayOutputStream err = new ByteArrayOutputStream();

		int exit = VaultLimitsCommand.execute(new String[] { vault.getPath() }, null,
			new PrintStream(out), new PrintStream(err));

		assertEquals(VaultLimitsCommand.NOT_STARTED, exit);
		assertEquals("", text(out));
		assertTrue(text(err).contains("no terminal"), text(err));
		assertNull(VaultLimitsMain.promptOf(null), "no console, no prompt");
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("argumentsThatStartNothing")
	@DisplayName("execute starts nothing and asks for no password when the arguments are wrong")
	void execute_wrongArguments_startsNothing(final String name, final String[] arguments)
	{
		AtomicBoolean asked = new AtomicBoolean();
		ByteArrayOutputStream err = new ByteArrayOutputStream();

		int exit = VaultLimitsCommand.execute(arguments, text -> {
			asked.set(true);
			return new char[0];
		}, new PrintStream(new ByteArrayOutputStream()), new PrintStream(err));

		assertEquals(VaultLimitsCommand.NOT_STARTED, exit, name);
		assertFalse(asked.get(), name + ": the password was asked for");
		assertTrue(text(err).contains("measure-vault-limits"), text(err));
	}

	static Stream<Arguments> argumentsThatStartNothing()
	{
		return Stream.of(Arguments.of("no vault", new String[0]),
			Arguments.of("three paths",
				new String[] { "/one/vault-x.mcrdb", "/two/key-y.pem", "/three/z.bin" }),
			Arguments.of("a vault that is no file", new String[] { "/no/such/vault.mcrdb" }),
			Arguments.of("a key file that is no file",
				new String[] { "/no/such/vault.mcrdb", "/no/such/key.pem" }));
	}

	@Test
	@DisplayName("a vault without a key file and an empty password starts nothing, and the empty array is overwritten")
	void execute_anEmptyPasswordWithoutAKeyFile_startsNothing(@TempDir final File directory)
		throws IOException
	{
		File vault = vaultOf(new Fixture("vault-7.2.mcrdb", "", false), directory);
		ByteArrayOutputStream err = new ByteArrayOutputStream();

		int exit = VaultLimitsCommand.execute(new String[] { vault.getPath() }, text -> new char[0],
			new PrintStream(new ByteArrayOutputStream()), new PrintStream(err));

		assertEquals(VaultLimitsCommand.NOT_STARTED, exit);
		assertTrue(text(err).contains("needs its master password"), text(err));
	}

	static Stream<Arguments> errorsOfTheJvm()
	{
		return Stream.of(Arguments.of("an OutOfMemoryError", new OutOfMemoryError("secret text")),
			Arguments.of("a StackOverflowError", new StackOverflowError("secret text")));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("errorsOfTheJvm")
	@DisplayName("an error of the JVM is reported as not measured with a code of its own, never as a refusal of the vault")
	void measure_anErrorOfTheJvm_isNotMeasuredAndNotARefusal(final String name,
		final VirtualMachineError error)
	{
		AtomicBoolean thrown = new AtomicBoolean();
		ApplicationModelBean model = new ApplicationModelBean()
		{
			@Override
			public Map<Long, TreeIdNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>> getRootTreeAsMap()
			{
				if (!thrown.getAndSet(true))
				{
					throw error;
				}
				return null;
			}
		};
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ByteArrayOutputStream err = new ByteArrayOutputStream();

		int exit = VaultLimitsCommand.measure(model, context(), new PrintStream(out),
			new PrintStream(err));

		assertEquals(VaultLimitsCommand.EXHAUSTED, exit, name);
		assertEquals("", text(out));
		assertTrue(
			text(err).startsWith(
				"not measured: the JVM stopped with " + error.getClass().getSimpleName()),
			text(err));
		assertTrue(text(err).contains("XMX="), "it says how to give the JVM more heap");
		assertFalse(text(err).contains("secret text"), "the message of the error is not printed");
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("argumentsThatStartNothing")
	@DisplayName("what is told when nothing starts holds no path or argument the caller gave")
	void execute_wrongArguments_printsNoPathOfTheArguments(final String name,
		final String[] arguments)
	{
		ByteArrayOutputStream err = new ByteArrayOutputStream();

		VaultLimitsCommand.execute(arguments, text -> new char[0],
			new PrintStream(new ByteArrayOutputStream()), new PrintStream(err));

		for (String argument : arguments)
		{
			assertFalse(text(err).contains(argument), name + ": the message holds an argument");
		}
	}

	@Test
	@DisplayName("a failed open holds no path of the vault or of the key file, on the output or on the error stream")
	void execute_aFailedOpen_printsNoPathOfTheArguments(@TempDir final File directory)
		throws IOException
	{
		File vault = vaultOf(new Fixture("vault-7.2-key-file.mcrdb", "", true), directory);
		File keyFile = copy("/pem/private.pem", new File(directory, "private.pem"));
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ByteArrayOutputStream err = new ByteArrayOutputStream();

		int exit = VaultLimitsCommand.execute(new String[] { vault.getPath(), keyFile.getPath() },
			text -> TestPasswords.throwawayChars(), new PrintStream(out), new PrintStream(err));

		assertEquals(VaultLimitsCommand.FAILED, exit);
		String everything = text(out) + text(err);
		assertFalse(everything.contains(directory.getPath()), "the directory is not printed");
		assertFalse(everything.contains(vault.getName()), "the vault's file name is not printed");
		assertFalse(everything.contains(keyFile.getName()), "the key file's name is not printed");
	}

	private static boolean hasContent(final char[] characters)
	{
		return characters != null && new String(characters).chars().anyMatch(each -> each != 0);
	}
}
