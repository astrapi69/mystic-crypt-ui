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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Locking is a list of steps, and each of them runs whatever became of the ones before it
 */
class LockStepsTest
{

	static Stream<Named<Runnable>> failures()
	{
		return Stream.of(Named.of("an exception", () -> {
			throw new IllegalStateException("a window fails");
		}), Named.of("a class of a plugin that is gone", () -> {
			throw new NoClassDefFoundError("a/plugin/Class");
		}));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("failures")
	@DisplayName("the steps after a failed one still run, in their order, and the failure is logged")
	void theStepsAfterAFailedOneRun(final Runnable failure)
	{
		List<String> done = new ArrayList<>();
		List<LogRecord> logged = new ArrayList<>();
		Handler recorder = new Handler()
		{
			@Override
			public void publish(final LogRecord entry)
			{
				logged.add(entry);
			}

			@Override
			public void flush()
			{
				// nothing is buffered
			}

			@Override
			public void close()
			{
				// nothing is open
			}
		};
		Logger logger = Logger.getLogger(LockSteps.class.getName());
		logger.addHandler(recorder);
		try
		{
			assertDoesNotThrow(() -> LockSteps.runEach(() -> done.add("before"), failure,
				() -> done.add("after"), failure, () -> done.add("last")));
		}
		finally
		{
			logger.removeHandler(recorder);
		}

		assertEquals(List.of("before", "after", "last"), done);
		assertEquals(List.of(Level.SEVERE, Level.SEVERE),
			logged.stream().map(LogRecord::getLevel).toList());
		assertEquals(2, logged.stream().filter(entry -> entry.getThrown() != null).count(),
			"the log names no reason");
	}

	@Test
	@DisplayName("without a failure every step runs once, in its order")
	void everyStepRunsOnce()
	{
		List<Integer> done = new ArrayList<>();

		LockSteps.runEach(() -> done.add(1), () -> done.add(2), () -> done.add(3));

		assertEquals(List.of(1, 2, 3), done);
	}
}
