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

import static java.lang.foreign.ValueLayout.ADDRESS;
import static java.lang.foreign.ValueLayout.JAVA_INT;
import static java.lang.foreign.ValueLayout.JAVA_LONG;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.StructLayout;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.VarHandle;

/**
 * The three calls into the C library of Linux that harden a process. The core file size limit and
 * the dumpable flag are read back from the kernel rather than trusted from the return value; the
 * memory lock, which only warns, is taken from its return value. Only loaded on Linux
 */
final class LinuxProcessCalls
{

	/** {@code RLIMIT_CORE} of {@code <sys/resource.h>} */
	private static final int RLIMIT_CORE = 4;

	/** {@code PR_GET_DUMPABLE} of {@code <linux/prctl.h>} */
	private static final int PR_GET_DUMPABLE = 3;

	/** {@code PR_SET_DUMPABLE} of {@code <linux/prctl.h>} */
	private static final int PR_SET_DUMPABLE = 4;

	/**
	 * {@code MCL_CURRENT | MCL_FUTURE | MCL_ONFAULT} of {@code <sys/mman.h>}, except on POWER,
	 * whose values differ: there the kernel refuses these, which reads as memory that is not locked
	 */
	private static final int LOCK_CURRENT_AND_FUTURE_ON_FAULT = 1 | 2 | 4;

	/** {@code struct rlimit}: two {@code rlim_t}, which are 64 bits wide on 64-bit Linux */
	private static final StructLayout RLIMIT = MemoryLayout
		.structLayout(JAVA_LONG.withName("rlim_cur"), JAVA_LONG.withName("rlim_max"));

	private static final VarHandle SOFT_LIMIT = RLIMIT
		.varHandle(MemoryLayout.PathElement.groupElement("rlim_cur"));

	private static final VarHandle HARD_LIMIT = RLIMIT
		.varHandle(MemoryLayout.PathElement.groupElement("rlim_max"));

	private static final StructLayout CALL_STATE = Linker.Option.captureStateLayout();

	private static final VarHandle ERRNO = CALL_STATE
		.varHandle(MemoryLayout.PathElement.groupElement("errno"));

	private final MethodHandle setrlimit;

	private final MethodHandle getrlimit;

	private final MethodHandle prctl;

	private final MethodHandle mlockall;

	/**
	 * Looks the three calls up in the C library the JVM runs with
	 */
	LinuxProcessCalls()
	{
		Linker linker = Linker.nativeLinker();
		FunctionDescriptor limitCall = FunctionDescriptor.of(JAVA_INT, JAVA_INT, ADDRESS);
		setrlimit = linker.downcallHandle(find(linker, "setrlimit"), limitCall);
		getrlimit = linker.downcallHandle(find(linker, "getrlimit"), limitCall);
		// prctl is declared variadic in glibc and musl: int prctl(int option, ...)
		prctl = linker.downcallHandle(find(linker, "prctl"),
			FunctionDescriptor.of(JAVA_INT, JAVA_INT, JAVA_LONG),
			Linker.Option.firstVariadicArg(1));
		mlockall = linker.downcallHandle(find(linker, "mlockall"),
			FunctionDescriptor.of(JAVA_INT, JAVA_INT), Linker.Option.captureCallState("errno"));
	}

	private static MemorySegment find(final Linker linker, final String name)
	{
		return linker.defaultLookup().find(name).orElseThrow(
			() -> new IllegalStateException("the C library of this JVM has no function " + name));
	}

	/**
	 * Sets the soft and the hard core file size limit to zero, so no crash writes a core file
	 *
	 * @return whether both limits read back as zero
	 */
	boolean setCoreFileSizeToZero()
	{
		try (Arena arena = Arena.ofConfined())
		{
			MemorySegment limit = arena.allocate(RLIMIT);
			SOFT_LIMIT.set(limit, 0L, 0L);
			HARD_LIMIT.set(limit, 0L, 0L);
			int set = (int)setrlimit.invokeExact(RLIMIT_CORE, limit);
			MemorySegment readBack = arena.allocate(RLIMIT);
			int got = (int)getrlimit.invokeExact(RLIMIT_CORE, readBack);
			return set == 0 && got == 0 && (long)SOFT_LIMIT.get(readBack, 0L) == 0L
				&& (long)HARD_LIMIT.get(readBack, 0L) == 0L;
		}
		catch (Throwable failed)
		{
			throw new IllegalStateException("setrlimit or getrlimit could not be called", failed);
		}
	}

	/**
	 * Makes the process not dumpable: no core file, no ptrace and no {@code /proc/<pid>/mem} for
	 * another process of the same user
	 *
	 * @return whether the dumpable flag reads back as zero
	 */
	boolean makeNotDumpable()
	{
		try
		{
			int set = (int)prctl.invokeExact(PR_SET_DUMPABLE, 0L);
			int dumpable = (int)prctl.invokeExact(PR_GET_DUMPABLE, 0L);
			return set == 0 && dumpable == 0;
		}
		catch (Throwable failed)
		{
			throw new IllegalStateException("prctl could not be called", failed);
		}
	}

	/**
	 * Tries to lock every page of the process, now and later, as it is touched, so none is swapped
	 * out; without the capability or a large enough lock limit the kernel refuses
	 *
	 * @return 0 when the memory is locked, else the error number the kernel gave
	 */
	int lockAllMemory()
	{
		try (Arena arena = Arena.ofConfined())
		{
			MemorySegment callState = arena.allocate(CALL_STATE);
			int locked = (int)mlockall.invokeExact(callState, LOCK_CURRENT_AND_FUTURE_ON_FAULT);
			return locked == 0 ? 0 : (int)ERRNO.get(callState, 0L);
		}
		catch (Throwable failed)
		{
			throw new IllegalStateException("mlockall could not be called", failed);
		}
	}
}
