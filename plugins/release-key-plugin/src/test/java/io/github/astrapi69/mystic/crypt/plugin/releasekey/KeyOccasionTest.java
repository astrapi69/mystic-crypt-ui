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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * The order of the steps with a release key, by what would go wrong in another one
 */
class KeyOccasionTest
{

	/** The steps after which there is a file gpg does not know yet */
	private static final Set<KeyStep> WRITES_WHAT_GPG_HAS_TO_KNOW = Set.of(KeyStep.SUBKEY,
		KeyStep.EXTEND, KeyStep.REVOKE, KeyStep.REVOKE_AT_ONCE);

	@ParameterizedTest
	@EnumSource(KeyOccasion.class)
	@DisplayName("gpg takes what a step made right after it, and everybody else gets it right after gpg")
	void whatAStepMade_isImportedAndPublishedAtOnce(final KeyOccasion occasion)
	{
		List<KeyStep> steps = occasion.steps();

		int madeSomething = 0;
		for (int place = 0; place < steps.size(); place++)
		{
			if (WRITES_WHAT_GPG_HAS_TO_KNOW.contains(steps.get(place)))
			{
				madeSomething++;
				assertEquals(List.of(KeyStep.IMPORT, KeyStep.PUBLISH),
					steps.subList(place + 1, place + 3), "after " + steps.get(place));
			}
		}
		assertTrue(madeSomething > 0, "there is a step that makes something");
		assertEquals(madeSomething, steps.stream().filter(step -> step == KeyStep.IMPORT).count(),
			"nothing else is imported");
	}

	@ParameterizedTest
	@EnumSource(KeyOccasion.class)
	@DisplayName("the media are copied once gpg knows what changed, since the copy takes it from there, "
		+ "and looked at last")
	void theMedia_comeAfterTheImport(final KeyOccasion occasion)
	{
		List<KeyStep> steps = occasion.steps();

		assertTrue(steps.indexOf(KeyStep.IMPORT) < steps.indexOf(KeyStep.COPY_OFFLINE),
			steps.toString());
		assertEquals(KeyStep.CHECK_THE_MEDIA, steps.getLast());
	}

	@Test
	@DisplayName("a build server gets a new subkey only after the key servers have it, and the old one is "
		+ "revoked only after the server signs with the new one")
	void aNewSubkey_isPublishedBeforeItSigns()
	{
		List<KeyStep> steps = KeyOccasion.NEW_SUBKEY.steps();

		assertTrue(steps.indexOf(KeyStep.PUBLISH) < steps.indexOf(KeyStep.BUILD_SERVER),
			steps.toString());
		assertTrue(steps.indexOf(KeyStep.BUILD_SERVER) < steps.indexOf(KeyStep.REVOKE),
			steps.toString());
	}

	@Test
	@DisplayName("a subkey somebody else may have is revoked and published before anything else is done")
	void aSubkeyInOtherHands_goesFirst()
	{
		List<KeyStep> steps = KeyOccasion.IN_OTHER_HANDS.steps();

		assertEquals(List.of(KeyStep.REVOKE_AT_ONCE, KeyStep.IMPORT, KeyStep.PUBLISH),
			steps.subList(0, 3));
		assertFalse(steps.contains(KeyStep.REVOKE), "there is no second one to revoke");
	}

	@Test
	@DisplayName("what still has to count is signed again once the key servers have the new subkey")
	void whatHasToCount_isSignedAgainWithThePublishedSubkey()
	{
		List<KeyStep> steps = KeyOccasion.IN_OTHER_HANDS.steps();

		assertTrue(steps.indexOf(KeyStep.SUBKEY) < steps.lastIndexOf(KeyStep.PUBLISH),
			steps.toString());
		assertTrue(steps.lastIndexOf(KeyStep.PUBLISH) < steps.indexOf(KeyStep.SIGN_AGAIN),
			steps.toString());
		assertEquals(List.of(KeyOccasion.IN_OTHER_HANDS), Stream.of(KeyOccasion.values())
			.filter(occasion -> occasion.steps().contains(KeyStep.SIGN_AGAIN)).toList());
	}

	@Test
	@DisplayName("a later expiry makes no new key, so nothing is revoked and a build server gets nothing")
	void aLaterExpiry_leavesTheBuildServerAlone()
	{
		List<KeyStep> steps = KeyOccasion.LATER_EXPIRY.steps();

		assertEquals(List.of(), steps.stream().filter(Set.of(KeyStep.SUBKEY, KeyStep.BUILD_SERVER,
			KeyStep.REVOKE, KeyStep.REVOKE_AT_ONCE)::contains).toList());
	}
}
