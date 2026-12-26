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
package io.github.astrapi69.mystic.crypt.signing;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import io.github.astrapi69.mystic.crypt.hardened.Hardening;

/**
 * A child process that plays a script (mystic-crypt-ui#1447): it writes a first line, takes what it
 * is given on its standard input and ends with an exit code. It keeps the very arrays it is given,
 * so a test sees whether they were overwritten, and how much had been written to it when its first
 * line was read
 */
final class ScriptedChild extends Process
{

	/** The report of a child that holds every required protection */
	static final String PROTECTED = new Hardening(true, true, true, true, true, true, true, 0)
		.toReportLine();

	private final InputStream output;

	private final int exitCode;

	/** Every array written to the child, the array itself and not a copy */
	private final List<byte[]> givenArrays = new ArrayList<>();

	/** What was written to the child, as it was at that moment */
	private final ByteArrayOutputStream given = new ByteArrayOutputStream();

	private final CountDownLatch ended = new CountDownLatch(1);

	private final CountDownLatch firstRead = new CountDownLatch(1);

	private int givenWhenTheFirstLineWasRead = -1;

	private boolean inputClosed;

	private IOException refusesInput;

	private boolean neverEndsByItself;

	private Duration waitedFor;

	private ScriptedChild(final InputStream output, final int exitCode)
	{
		this.output = output;
		this.exitCode = exitCode;
	}

	/**
	 * A child that writes its lines at once and then ends
	 *
	 * @param firstLine
	 *            the line that should be its report
	 * @param answer
	 *            what it writes after the report
	 * @param exitCode
	 *            its exit code
	 * @return the child
	 */
	static ScriptedChild that(final String firstLine, final String answer, final int exitCode)
	{
		return new ScriptedChild(
			new ByteArrayInputStream((firstLine + "\n" + answer).getBytes(StandardCharsets.UTF_8)),
			exitCode);
	}

	/**
	 * A child that never writes a line, until it is ended
	 *
	 * @return the child
	 */
	static ScriptedChild thatHangsBeforeItsReport()
	{
		CountDownLatch[] end = new CountDownLatch[1];
		ScriptedChild hanging = new ScriptedChild(new InputStream()
		{
			@Override
			public int read() throws IOException
			{
				boolean interrupted = false;
				while (true)
				{
					try
					{
						end[0].await();
						break;
					}
					catch (InterruptedException aReadOfAPipeIsNotInterrupted)
					{
						interrupted = true;
					}
				}
				if (interrupted)
				{
					Thread.currentThread().interrupt();
				}
				return -1;
			}
		}, 137);
		end[0] = hanging.ended;
		hanging.neverEndsByItself = true;
		return hanging;
	}

	/**
	 * Lets the child run on after it has its input, until it is ended
	 *
	 * @return this child
	 */
	ScriptedChild thatNeverEndsByItself()
	{
		neverEndsByItself = true;
		return this;
	}

	/**
	 * Lets every write to the child fail
	 *
	 * @param failure
	 *            what the write fails with
	 * @return this child
	 */
	ScriptedChild thatRefusesInput(final IOException failure)
	{
		refusesInput = failure;
		return this;
	}

	byte[] given()
	{
		return given.toByteArray();
	}

	List<byte[]> givenArrays()
	{
		return givenArrays;
	}

	int givenWhenTheFirstLineWasRead()
	{
		return givenWhenTheFirstLineWasRead;
	}

	boolean inputClosed()
	{
		return inputClosed;
	}

	/** How long the parent was willing to wait the first time it waited for the end */
	Duration waitedFor()
	{
		return waitedFor;
	}

	/** Waits until the parent reads the child's first line */
	void awaitTheFirstRead() throws InterruptedException
	{
		firstRead.await();
	}

	boolean wasEnded()
	{
		return ended.getCount() == 0;
	}

	@Override
	public OutputStream getOutputStream()
	{
		return new OutputStream()
		{
			@Override
			public void write(final int single) throws IOException
			{
				write(new byte[] { (byte)single }, 0, 1);
			}

			@Override
			public void write(final byte[] bytes, final int offset, final int length)
				throws IOException
			{
				givenArrays.add(bytes);
				if (refusesInput != null)
				{
					throw refusesInput;
				}
				given.write(bytes, offset, length);
			}

			@Override
			public void close()
			{
				inputClosed = true;
			}
		};
	}

	@Override
	public InputStream getInputStream()
	{
		return new InputStream()
		{
			@Override
			public int read() throws IOException
			{
				rememberWhatWasGiven();
				return output.read();
			}

			@Override
			public int read(final byte[] buffer, final int offset, final int length)
				throws IOException
			{
				rememberWhatWasGiven();
				return output.read(buffer, offset, length);
			}

			private void rememberWhatWasGiven()
			{
				if (givenWhenTheFirstLineWasRead < 0)
				{
					givenWhenTheFirstLineWasRead = given.size();
				}
				firstRead.countDown();
			}
		};
	}

	@Override
	public InputStream getErrorStream()
	{
		return InputStream.nullInputStream();
	}

	@Override
	public int waitFor() throws InterruptedException
	{
		if (neverEndsByItself)
		{
			ended.await();
		}
		return exitCode;
	}

	/**
	 * Does not wait: a child that never ends by itself is reported as still running at once. An
	 * interrupted thread is told so, as by a real child
	 */
	@Override
	public boolean waitFor(final long timeout, final TimeUnit unit) throws InterruptedException
	{
		if (Thread.interrupted())
		{
			throw new InterruptedException();
		}
		if (waitedFor == null)
		{
			waitedFor = Duration.of(timeout, unit.toChronoUnit());
		}
		return !neverEndsByItself || wasEnded();
	}

	@Override
	public int exitValue()
	{
		if (neverEndsByItself && !wasEnded())
		{
			throw new IllegalThreadStateException("the child runs on");
		}
		return exitCode;
	}

	@Override
	public void destroy()
	{
		ended.countDown();
	}

	@Override
	public Process destroyForcibly()
	{
		destroy();
		return this;
	}
}
