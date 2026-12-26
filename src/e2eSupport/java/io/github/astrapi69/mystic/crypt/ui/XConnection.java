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
package io.github.astrapi69.mystic.crypt.ui;

import static java.lang.foreign.ValueLayout.ADDRESS;
import static java.lang.foreign.ValueLayout.JAVA_INT;
import static java.lang.foreign.ValueLayout.JAVA_LONG;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.StructLayout;
import java.lang.foreign.SymbolLookup;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.VarHandle;
import java.time.Duration;

/**
 * A connection of its own to the X server of {@code DISPLAY}, through the libX11 that Swing uses as
 * well. The X server gives the windows of a connection their ids from the start of a range, and the
 * range of a connection that ended to the next one that opens, so the first window of two such
 * connections has the same id, as the windows of two test JVMs do that run one after the other.
 * Used by one thread
 */
final class XConnection implements AutoCloseable
{

	/** {@code DestroyNotify} of {@code <X11/X.h>} */
	private static final int DESTROY_NOTIFY = 17;

	/** {@code ReparentNotify} of {@code <X11/X.h>} */
	private static final int REPARENT_NOTIFY = 21;

	/** {@code StructureNotifyMask} of {@code <X11/X.h>} */
	private static final long STRUCTURE_NOTIFY_MASK = 1L << 17;

	/** {@code SubstructureNotifyMask | SubstructureRedirectMask} of {@code <X11/X.h>} */
	private static final long SUBSTRUCTURE_MASKS = 1L << 19 | 1L << 20;

	/** How long the window manager runs between two holds: a small part of what framing takes */
	private static final long SLICE_NANOS = 20_000;

	/** {@code XEvent} of {@code <X11/Xlib.h>}: a union padded to 24 longs */
	private static final long EVENT_BYTES = 24 * JAVA_LONG.byteSize();

	/** {@code XDestroyWindowEvent} of {@code <X11/Xlib.h>} on 64-bit Linux */
	private static final StructLayout DESTROY_WINDOW_EVENT = MemoryLayout.structLayout(
		JAVA_INT.withName("type"), MemoryLayout.paddingLayout(4), JAVA_LONG.withName("serial"),
		JAVA_INT.withName("send_event"), MemoryLayout.paddingLayout(4), ADDRESS.withName("display"),
		JAVA_LONG.withName("event"), JAVA_LONG.withName("window"));

	private static final VarHandle TYPE = field("type");

	private static final VarHandle EVENT = field("event");

	private static final VarHandle WINDOW = field("window");

	private static final SymbolLookup X11 = SymbolLookup.libraryLookup("libX11.so.6",
		Arena.global());

	private static final MethodHandle OPEN = function("XOpenDisplay",
		FunctionDescriptor.of(ADDRESS, ADDRESS));

	private static final MethodHandle ROOT = function("XDefaultRootWindow",
		FunctionDescriptor.of(JAVA_LONG, ADDRESS));

	private static final MethodHandle CREATE = function("XCreateSimpleWindow",
		FunctionDescriptor.of(JAVA_LONG, ADDRESS, JAVA_LONG, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_INT,
			JAVA_INT, JAVA_LONG, JAVA_LONG));

	private static final MethodHandle SELECT_INPUT = function("XSelectInput",
		FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_LONG, JAVA_LONG));

	private static final MethodHandle MAP = function("XMapWindow",
		FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_LONG));

	private static final MethodHandle PENDING = function("XPending",
		FunctionDescriptor.of(JAVA_INT, ADDRESS));

	private static final MethodHandle NEXT_EVENT = function("XNextEvent",
		FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS));

	private static final MethodHandle SEND_EVENT = function("XSendEvent",
		FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_LONG, JAVA_INT, JAVA_LONG, ADDRESS));

	private static final MethodHandle SYNC = function("XSync",
		FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT));

	private static final MethodHandle CLOSE = function("XCloseDisplay",
		FunctionDescriptor.of(JAVA_INT, ADDRESS));

	private final MemorySegment display;

	private final long root;

	private boolean open = true;

	/**
	 * Connects to the X server that {@code DISPLAY} names
	 */
	XConnection()
	{
		try
		{
			display = (MemorySegment)OPEN.invokeExact(MemorySegment.NULL);
			if (MemorySegment.NULL.equals(display))
			{
				throw new IllegalStateException(
					"no X server answers on DISPLAY=" + System.getenv("DISPLAY"));
			}
			root = (long)ROOT.invokeExact(display);
		}
		catch (Throwable failed)
		{
			throw notCalled("XOpenDisplay", failed);
		}
	}

	private static VarHandle field(final String name)
	{
		return DESTROY_WINDOW_EVENT.varHandle(MemoryLayout.PathElement.groupElement(name));
	}

	private static MethodHandle function(final String name, final FunctionDescriptor descriptor)
	{
		return Linker.nativeLinker().downcallHandle(X11.find(name).orElseThrow(
			() -> new IllegalStateException("libX11 has no function " + name)), descriptor);
	}

	private static IllegalStateException notCalled(final String name, final Throwable failed)
	{
		return failed instanceof IllegalStateException said
			? said
			: new IllegalStateException(name + " could not be called", failed);
	}

	/**
	 * Creates a window directly under the root and asks for it to be shown
	 *
	 * @return the id of the window
	 */
	long showAWindow()
	{
		try
		{
			long window = (long)CREATE.invokeExact(display, root, 100, 100, 300, 200, 0, 0L, 0L);
			int selected = (int)SELECT_INPUT.invokeExact(display, window, STRUCTURE_NOTIFY_MASK);
			int mapped = (int)MAP.invokeExact(display, window);
			int synchronised = (int)SYNC.invokeExact(display, 0);
			return window;
		}
		catch (Throwable failed)
		{
			throw notCalled("a function that shows a window", failed);
		}
	}

	/**
	 * Ends this connection, and with it its window, while the window manager puts the window into a
	 * frame. The window manager runs in slices of {@link #SLICE_NANOS} and is held after each, so
	 * the window ends before the window manager goes on, however slow this JVM is. Closing at the
	 * event alone was too late on a runner for as long as the JVM had not compiled the way to it:
	 * 200 windows in a row (#962)
	 *
	 * @param windowManager
	 *            the window manager, which goes on when this returns
	 * @param limit
	 *            how long the window manager may take
	 * @throws AssertionError
	 *             if the window was not put into a frame in time
	 */
	void closeWhileFramed(final WindowManagerProcess windowManager, final Duration limit)
	{
		long deadline = System.nanoTime() + limit.toNanos();
		try (Arena arena = Arena.ofConfined())
		{
			MemorySegment event = arena.allocate(EVENT_BYTES, JAVA_LONG.byteAlignment());
			while (open && System.nanoTime() < deadline)
			{
				windowManager.hold();
				try
				{
					if (isReported(REPARENT_NOTIFY, event))
					{
						close();
					}
				}
				finally
				{
					windowManager.goOn();
				}
				long sliceEnd = System.nanoTime() + SLICE_NANOS;
				while (System.nanoTime() < sliceEnd)
				{
					Thread.onSpinWait();
				}
			}
		}
		if (open)
		{
			close();
			throw new AssertionError(
				"the window manager put the window into no frame within " + limit);
		}
	}

	/** Whether the X server has sent an event of the type; the events before it are taken off */
	private boolean isReported(final int type, final MemorySegment event)
	{
		try
		{
			int synchronised = (int)SYNC.invokeExact(display, 0);
			boolean reported = false;
			while (!reported && (int)PENDING.invokeExact(display) > 0)
			{
				int read = (int)NEXT_EVENT.invokeExact(display, event);
				reported = (int)TYPE.get(event, 0L) == type;
			}
			return reported;
		}
		catch (Throwable failed)
		{
			throw notCalled("a function that reads an event", failed);
		}
	}

	/**
	 * Tells the window manager that a window is gone, with the event the X server sends for that
	 *
	 * @param window
	 *            the id of the window
	 */
	void sayThatItIsGone(final long window)
	{
		try (Arena arena = Arena.ofConfined())
		{
			MemorySegment event = arena.allocate(EVENT_BYTES, JAVA_LONG.byteAlignment());
			TYPE.set(event, 0L, DESTROY_NOTIFY);
			EVENT.set(event, 0L, root);
			WINDOW.set(event, 0L, window);
			int sent = (int)SEND_EVENT.invokeExact(display, root, 0, SUBSTRUCTURE_MASKS, event);
			int synchronised = (int)SYNC.invokeExact(display, 0);
			if (sent == 0)
			{
				throw new IllegalStateException(
					"the event about window 0x" + Long.toHexString(window) + " was not sent");
			}
		}
		catch (Throwable failed)
		{
			throw notCalled("XSendEvent", failed);
		}
	}

	/**
	 * Ends the connection; the X server destroys its windows
	 */
	@Override
	public void close()
	{
		if (open)
		{
			open = false;
			try
			{
				int closed = (int)CLOSE.invokeExact(display);
			}
			catch (Throwable failed)
			{
				throw notCalled("XCloseDisplay", failed);
			}
		}
	}
}
