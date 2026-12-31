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
package io.github.astrapi69.mystic.crypt.write;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import io.github.astrapi69.mystic.crypt.ProjectsOfTheBuild;
import io.github.astrapi69.mystic.crypt.plugin.api.OverwriteConfirmation;

/**
 * Nothing writes over an existing file without going through the question, and what still does is
 * named here rather than remembered (#300).
 * <p>
 * The application answered "this file already exists" in three ways across 23 call sites: seven
 * refused through five separately written guards whose messages had already drifted apart, two
 * asked, and fourteen overwrote in silence. Two of the fourteen replaced a vault, which is data
 * loss on an ordinary menu item, and those two were migrated first.
 * <p>
 * The writers that need no question are listed below, each with the reason. A file that starts
 * overwriting tomorrow without the question and without being on the list fails here. A sweep alone
 * would hold until the next feature.
 */
class SilentOverwriteInventoryTest
{

	/**
	 * What can replace a file that is already there: the JDK's own calls, the writers of the
	 * libraries, and the two writers of this application that leave the question to their callers
	 */
	private static final Pattern OVERWRITING_WRITE = Pattern
		.compile("REPLACE_EXISTING|Files\\.write|Files\\.writeString|Files\\.newBufferedWriter|"
			+ "Files\\.newOutputStream|new FileOutputStream|new FileWriter|"
			+ "StoreFileExtensions\\.toFile|CertificateWriter\\.write|KeyWriter\\.write|"
			+ "KeePassExportFile\\.write|KeyStoreSupport\\.exportCertificate");

	/** Where the sources live, relative to the module root this test runs in */
	private static final List<Path> SOURCE_ROOTS = Stream
		.concat(ProjectsOfTheBuild.directories("src/main/java").stream(),
			Stream.of(Path.of("plugins")))
		.toList();

	/**
	 * The writers that replace a file without the question, each with the reason why that is right.
	 * A new writer appearing anywhere turns this test red until it is routed through
	 * {@link OverwriteConfirmation} or named here.
	 */
	private static final Map<String, String> NEEDS_NO_QUESTION = Map.ofEntries(
		Map.entry("ChecksumSupport.java", "derived: the checksum file, its caller already asks"),
		Map.entry("CertificateMenuContribution.java", "derived: the wizard refuses on its own"),
		Map.entry("ConversionSupport.java", "derived: refuses on its own, one of the five guards"),
		Map.entry("FileCryptSupport.java", "derived: refuses on its own"),
		Map.entry("KeygenSupport.java", "key material: the window that calls it asks (#882)"),
		Map.entry("PrivateKeyFile.java", "key material: the dialog that calls it asks (#882)"),
		Map.entry("KeyStoreSupport.java",
			"the open key store, writing to its OWN file; its panel asks before an export"),
		Map.entry("KeyStoreCreation.java",
			"a new key store: refuses a file that holds something, and empties again only what a "
				+ "failed creation wrote into an empty one"),
		Map.entry("MenuLayoutSupport.java", "internal state: the persisted menu layout"),
		Map.entry("SecretSharingPanel.java", "key material: refuses on its own, twice"),
		Map.entry("WalletVault.java",
			"key material, sealed: the wallet export refuses on its own (CREATE_NEW)"),
		Map.entry("KeePassExportFile.java",
			"derived from the vault: both exports that call it ask"),
		Map.entry("VaultFileWriter.java", "the vault itself, writing to its OWN file"),
		Map.entry("PluginSettingsStore.java", "internal state: plugin settings"),
		Map.entry("JsonFileStore.java",
			"internal state: settings and memos, one that cannot be read is kept aside first (#1082)"),
		Map.entry("PluginZipAdmission.java",
			"internal state: copies an installed plugin zip, after the install question"),
		Map.entry("PluginArchives.java",
			"internal state: the checksum of the zip a plugin directory was unpacked from (#998)"),
		Map.entry("PluginZipConsent.java",
			"internal state: the record of plugin zips the user accepted, replaced as a whole (#1093)"),
		Map.entry("PluginZipCopy.java", "a copy that refuses on its own (CREATE_NEW)"),
		Map.entry("PluginZipTrust.java",
			"a temporary file of its own, made for one call and deleted after it (#1093)"),
		Map.entry("FileSigning.java",
			"a temporary file of its own, made for one call and deleted after it; the signature is "
				+ "behind the question in SigningDialogs (#1447)"),
		Map.entry("KeyMaintenanceForPlugins.java",
			"a temporary file of its own, made for one call and deleted after it: the probe a copied "
				+ "key signs (#642)"),
		Map.entry("PublicKeyHandover.java",
			"a temporary file of its own, made for one call and deleted after it: the public key a "
				+ "revocation or a later expiry is written into (#642)"));

	@Test
	@DisplayName("every file that can overwrite is either behind the question or named with its reason")
	void everyOverwritingWriterIsBehindTheQuestionOrOnTheList() throws IOException
	{
		List<Path> sources = collectMainSources();
		assertTrue(sources.size() > 50,
			"the scan has to find the sources at all - an empty file set is not a clean result, "
				+ "it is a broken scan reporting green");

		TreeSet<String> unaccounted = writersWithoutTheQuestion(sources);
		unaccounted.removeAll(NEEDS_NO_QUESTION.keySet());

		assertTrue(unaccounted.isEmpty(),
			"these write over an existing file without the question and without being on the "
				+ "list: " + unaccounted
				+ ". Route the write through OverwriteConfirmation, or add it to NEEDS_NO_QUESTION "
				+ "with what it writes and why no question is needed - a silent writer arriving "
				+ "unnoticed is exactly what this test exists to stop (#300)");
	}

	@Test
	@DisplayName("every name on the list still belongs to a file that overwrites without the question")
	void everyNameOnTheListIsStillAWriterWithoutTheQuestion() throws IOException
	{
		TreeSet<String> outdated = new TreeSet<>(NEEDS_NO_QUESTION.keySet());
		outdated.removeAll(writersWithoutTheQuestion(collectMainSources()));

		assertTrue(outdated.isEmpty(),
			"these are on the list and overwrite nothing without the question any more: " + outdated
				+ ". Take them off NEEDS_NO_QUESTION, or the next writer in a file of "
				+ "that name is let through unread");
	}

	/**
	 * The names of the sources that can replace a file and never name the question
	 *
	 * @param sources
	 *            the sources to read
	 * @return the file names
	 * @throws IOException
	 *             if a source cannot be read
	 */
	private static TreeSet<String> writersWithoutTheQuestion(final List<Path> sources)
		throws IOException
	{
		TreeSet<String> names = new TreeSet<>();
		for (Path source : sources)
		{
			String content = Files.readString(source, StandardCharsets.UTF_8);
			if (OVERWRITING_WRITE.matcher(content).find()
				&& !content.contains("OverwriteConfirmation"))
			{
				names.add(source.getFileName().toString());
			}
		}
		return names;
	}

	/**
	 * Every production source of the application and of its plugins
	 *
	 * @return the java files under the main source sets
	 * @throws IOException
	 *             if the tree cannot be walked
	 */
	private static List<Path> collectMainSources() throws IOException
	{
		List<Path> sources = new ArrayList<>();
		for (Path root : SOURCE_ROOTS)
		{
			try (Stream<Path> walk = Files.walk(root))
			{
				walk.filter(path -> path.toString().endsWith(".java"))
					.filter(path -> path.toString().contains("main" + File.separator + "java"))
					.forEach(sources::add);
			}
		}
		return sources;
	}
}
