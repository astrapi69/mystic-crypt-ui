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
package io.github.astrapi69.mystic.crypt.app.file.xml;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertIterableEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.security.Security;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.astrapi69.gen.tree.BaseTreeNode;
import io.github.astrapi69.gen.tree.convert.BaseTreeNodeTransformer;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;
import io.github.astrapi69.mystic.crypt.TestPasswords;
import io.github.astrapi69.mystic.crypt.panel.dbtree.MysticCryptEntryModelBean;
import io.github.astrapi69.mystic.crypt.search.DatabaseSearchSupport;
import io.github.astrapi69.swing.renderer.tree.GenericTreeElement;

/**
 * A vault of 10,000 entries below the window (#1112): saved and opened through this build's own
 * password paths, searched where the menu and the toolbar search ask. Every entry comes back with
 * every field, and the times and the heap are printed as one {@code MEASURED #1112} line, which the
 * result file of this class keeps.
 * <p>
 * The times are reported, not asserted tightly: a tight limit fails on a loaded machine, a limit
 * far above the measurement still catches a step whose cost grows faster than the number of
 * entries. Against the application jar of 8.15 the same number of entries took 430 to 573 ms to
 * save, 462 to 508 ms to open and 3 to 8 ms to search (#1112); the limits here are ten seconds for
 * saving and for opening and one second for a search. The heap is reported only: a limit follows
 * once the numbers are known.
 */
class AVaultOfTenThousandEntriesTest
{

	private static final Duration SAVING_LIMIT = Duration.ofSeconds(10);

	private static final Duration OPENING_LIMIT = Duration.ofSeconds(10);

	private static final Duration SEARCH_LIMIT = Duration.ofSeconds(1);

	@BeforeAll
	static void registerBouncyCastle()
	{
		if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null)
		{
			Security.addProvider(new BouncyCastleProvider());
		}
	}

	@Test
	void isSavedOpenedAndSearchedWithEveryEntryBack(@TempDir final File directory)
	{
		char[] masterPassword = TestPasswords.throwawayChars();
		String termOfTheLastEntry = "needle-" + UUID.randomUUID();
		String termOfNoEntry = "absent-" + UUID.randomUUID();
		Written written = write(directory, masterPassword, termOfTheLastEntry);

		long heapBeforeOpening = usedHeapAfterACollection();
		Timed<ApplicationModelBean> opened = timed(
			() -> SampleVaults.open(written.vault(), masterPassword));
		long heapOfTheOpenVault = usedHeapAfterACollection() - heapBeforeOpening;
		BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> root = BaseTreeNodeTransformer
			.getRoot(opened.value().getRootTreeAsMap());
		Timed<List<String>> hit = search(root, termOfTheLastEntry);
		Timed<List<String>> miss = search(root, termOfNoEntry);

		System.out.println("MEASURED #1112 entries=" + written.lines().size() + " file="
			+ written.vault().length() + " bytes | save " + written.saving().toMillis()
			+ " ms | open " + opened.time().toMillis() + " ms | search, a term only the last"
			+ " entry holds: " + hit.time().toMillis() + " ms | search, a term nothing holds: "
			+ miss.time().toMillis() + " ms | heap in use after opening, above the heap before: "
			+ heapOfTheOpenVault + " bytes");

		assertAll(
			() -> assertEquals(TenThousandEntries.ENTRIES, written.lines().size(),
				"the vault holds the number of entries this class is named after"),
			() -> assertIterableEquals(written.lines(), SampleVaults.entryLines(opened.value()),
				"every entry comes back with every field"),
			() -> assertEquals(List.of(TenThousandEntries.nameOfGroup(TenThousandEntries.GROUPS)),
				hit.value(), "the term of the last entry finds its group and no other"),
			() -> assertEquals(List.of(), miss.value(), "a term nothing holds finds nothing"),
			() -> assertWithin(SAVING_LIMIT, written.saving(), "saving"),
			() -> assertWithin(OPENING_LIMIT, opened.time(), "opening"),
			() -> assertWithin(SEARCH_LIMIT, hit.time(), "the search that finds"),
			() -> assertWithin(SEARCH_LIMIT, miss.time(), "the search that finds nothing"));
	}

	/**
	 * Builds the vault and saves it. The model stays in here, so that the heap measured around the
	 * opening holds one vault and not two
	 */
	private static Written write(final File directory, final char[] masterPassword,
		final String termOfTheLastEntry)
	{
		ApplicationModelBean model = TenThousandEntries.model(termOfTheLastEntry);
		List<String> lines = SampleVaults.entryLines(model);
		Timed<File> saved = timed(() -> SampleVaults.save(model, directory, masterPassword));
		return new Written(saved.value(), lines, saved.time());
	}

	private static Timed<List<String>> search(
		final BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long> root,
		final String term)
	{
		Timed<List<BaseTreeNode<GenericTreeElement<List<MysticCryptEntryModelBean>>, Long>>> matches = timed(
			() -> DatabaseSearchSupport.findMatches(root, term));
		return new Timed<>(matches.value().stream().map(node -> node.getValue().getName()).toList(),
			matches.time());
	}

	private static <T> Timed<T> timed(final Supplier<T> step)
	{
		long started = System.nanoTime();
		T value = step.get();
		return new Timed<>(value, Duration.ofNanos(System.nanoTime() - started));
	}

	/**
	 * The heap in use once the JVM was asked to collect. A request is all the JDK offers, which is
	 * why the number is reported and not asserted
	 */
	private static long usedHeapAfterACollection()
	{
		Runtime runtime = Runtime.getRuntime();
		runtime.gc();
		return runtime.totalMemory() - runtime.freeMemory();
	}

	private static void assertWithin(final Duration limit, final Duration time, final String step)
	{
		assertTrue(time.compareTo(limit) <= 0,
			() -> step + " took " + time.toMillis() + " ms, the limit is " + limit.toMillis());
	}

	private record Written(File vault, List<String> lines, Duration saving) {
	}

	private record Timed<T> (T value, Duration time) {
	}
}
