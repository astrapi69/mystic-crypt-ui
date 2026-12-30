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
package io.github.astrapi69.mystic.crypt.lock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * What {@link IdleLockWatchdog} does with what a user interface tells it (#1436). What it decides
 * is in {@link IdleLockDecisionTest}.
 */
class IdleLockWatchdogTest
{

	private static final long FIFTEEN_MINUTES = Duration.ofMinutes(15).toMillis();

	private final AtomicLong clock = new AtomicLong(Duration.ofHours(9).toMillis());

	private final UserInterfaceDouble userInterface = new UserInterfaceDouble();

	private final List<String> doneToTheWorkspace = new ArrayList<>();

	private IdleLockWatchdog watchdog;

	@BeforeEach
	void watchAWorkspaceThatLocksAfterFifteenMinutes()
	{
		watchdog = new IdleLockWatchdog(new SignedInWorkspace(), () -> 15,
			() -> IdleLockDecision.OFF, clock::get);
	}

	@Test
	@DisplayName("the check locks a workspace whose user has been away")
	void aCheckLocksTheWorkspace_whenTheUserHasBeenAway()
	{
		watchdog.start(userInterface);

		clock.addAndGet(FIFTEEN_MINUTES);
		userInterface.check.run();

		assertEquals(List.of("locked"), doneToTheWorkspace);
	}

	@Test
	@DisplayName("what the user does puts the lock off")
	void aCheckLocksNothing_whenTheUserDidSomethingSince()
	{
		watchdog.start(userInterface);

		clock.addAndGet(FIFTEEN_MINUTES - 1);
		userInterface.somethingWasDone.run();
		clock.addAndGet(FIFTEEN_MINUTES - 1);
		userInterface.check.run();

		assertEquals(List.of(), doneToTheWorkspace);
	}

	@Test
	@DisplayName("a check is not something the user did")
	void aCheckDoesNotPutTheLockOff()
	{
		watchdog.start(userInterface);

		clock.addAndGet(FIFTEEN_MINUTES - 1);
		userInterface.check.run();
		clock.addAndGet(1);
		userInterface.check.run();

		assertEquals(List.of("locked"), doneToTheWorkspace,
			"a clock that resets itself never fires");
	}

	@Test
	@DisplayName("the time before the start does not count as idle")
	void theIdleTimeBeginsWithTheStart()
	{
		clock.addAndGet(FIFTEEN_MINUTES);

		watchdog.start(userInterface);

		assertEquals(0L, watchdog.idleMillis());
	}

	@Test
	@DisplayName("it is checked often enough to lock within seconds of the timeout")
	void theIntervalIsTenSeconds()
	{
		watchdog.start(userInterface);

		assertEquals(Duration.ofSeconds(10), userInterface.interval);
	}

	@Test
	@DisplayName("a second start watches nothing twice, and the stop ends the one that runs")
	void aSecondStartIsNoSecondWatch()
	{
		UserInterfaceDouble another = new UserInterfaceDouble();
		watchdog.start(userInterface);

		watchdog.start(another);
		watchdog.stop();

		assertEquals(0, another.starts);
		assertEquals(1, userInterface.stops);
	}

	@Test
	@DisplayName("it is stopped once, and can be started again")
	void aStoppedWatchdogCanStartAgain()
	{
		watchdog.stop();
		assertEquals(0, userInterface.stops, "nothing was watched yet");

		watchdog.start(userInterface);
		watchdog.stop();
		watchdog.stop();
		assertEquals(1, userInterface.stops);

		watchdog.start(userInterface);
		assertEquals(2, userInterface.starts);
		assertNotNull(userInterface.check);
	}

	/** A user interface whose user and clock are the test */
	private static final class UserInterfaceDouble implements UserActivity
	{
		private Runnable somethingWasDone;

		private Runnable check;

		private Duration interval;

		private int starts;

		private int stops;

		@Override
		public void watch(final Runnable onActivity, final Duration everyInterval,
			final Runnable onCheck)
		{
			assertFalse(starts > stops, "watched already");
			somethingWasDone = onActivity;
			interval = everyInterval;
			check = onCheck;
			starts++;
		}

		@Override
		public void stop()
		{
			check = null;
			stops++;
		}
	}

	/** An open vault whose user is signed in, and which only writes down what is done to it */
	private final class SignedInWorkspace implements LockableWorkspace
	{
		@Override
		public boolean isSignedIn()
		{
			return true;
		}

		@Override
		public boolean aVaultIsOpen()
		{
			return true;
		}

		@Override
		public boolean hasUnsavedChanges()
		{
			return false;
		}

		@Override
		public void lock()
		{
			doneToTheWorkspace.add("locked");
		}

		@Override
		public void closeVault()
		{
			doneToTheWorkspace.add("closed");
		}
	}
}
