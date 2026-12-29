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
package io.github.astrapi69.mystic.crypt.plugin.lethenon;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import io.github.astrapi69.lethenon.BlockBody;
import io.github.astrapi69.lethenon.ChainFile;
import io.github.astrapi69.lethenon.ChainRejected;
import io.github.astrapi69.lethenon.transport.Outbound;
import io.github.astrapi69.lethenon.transport.PeerAddress;
import io.github.astrapi69.lethenon.transport.Sync;
import io.github.astrapi69.lethenon.transport.TestNetworkSeeds;

/**
 * Brings a chain file up to one node's tip through the chain library's {@link Sync#once}, and stops
 * (#530, lethenon#107).
 * <p>
 * No network or chain logic of its own: the library runs a node in memory that neither listens nor
 * discovers peers, takes from the one node only blocks its own replay verified, and writes the file
 * once, at the end, only when the chain grew. A file that does not exist yet starts from the node's
 * genesis block - trust on first use, which the window says. What this class adds is what has to be
 * decided before anything is sent: that a file was named, which node to ask - the one named, or the
 * test network's seed nodes when none is (#573) - and how the connection leaves this machine.
 * <p>
 * It takes a {@link Path} and text and returns the library's record, so it is testable without a
 * display (architecture.md layer 2: no Swing types in the support layer).
 */
public final class SyncSupport
{

	private static final Logger LOGGER = Logger.getLogger(SyncSupport.class.getName());

	/** How long a whole sync may take: the command line's default for {@code sync --within} */
	static final Duration WITHIN = Duration.ofSeconds(300);

	/** The test network's seed nodes, as the library names them (lethenon#197) */
	static final SeedNodes TEST_NETWORK_SEEDS = new SeedNodes()
	{
		@Override
		public boolean serve(final List<BlockBody> chain)
		{
			return TestNetworkSeeds.serve(chain);
		}

		@Override
		public List<PeerAddress> reachedThrough(final boolean tor)
		{
			return TestNetworkSeeds.reachedThrough(tor);
		}
	};

	private SyncSupport()
	{
	}

	/**
	 * A sync and the node it came from
	 *
	 * @param synced
	 *            what the sync did
	 * @param node
	 *            the node the blocks came from
	 * @param seedNode
	 *            whether no node was named and it was one of the test network's seed nodes (#573)
	 */
	public record SyncedFrom(Sync.Synced synced, PeerAddress node, boolean seedNode) {
	}

	/**
	 * The nodes a sync asks when none is named: the test network's seed nodes, here so that a test
	 * can stand in for them and never reach the real ones (#573)
	 */
	interface SeedNodes
	{
		/**
		 * @param chain
		 *            the chain file's blocks, empty for a new file
		 * @return whether these nodes serve that chain
		 */
		boolean serve(List<BlockBody> chain);

		/**
		 * @param tor
		 *            whether the connections go through a SOCKS proxy
		 * @return the addresses to ask, in order
		 */
		List<PeerAddress> reachedThrough(boolean tor);
	}

	/**
	 * Brings the chain file up to the tip of the node at the given address, or of the test
	 * network's seed nodes when none is given (#573)
	 *
	 * @param chainFile
	 *            the chain file, on the test network; one that does not exist yet starts from the
	 *            node's genesis block
	 * @param node
	 *            host:port of a running lethenon node; blank for the test network's seed nodes,
	 *            through Tor their onion addresses
	 * @param proxy
	 *            host:port of a SOCKS proxy the connections go through, for Tor usually
	 *            127.0.0.1:9050; blank for a direct connection
	 * @return what the sync did, and the node it came from
	 * @throws IOException
	 *             when the file cannot be read or written, or the node - with none named, every
	 *             seed node - cannot be reached, refuses, breaks off or does not hand over its tip
	 *             in time; the file is then as it was
	 * @throws IllegalArgumentException
	 *             when no file was named, no node was named for a chain the seed nodes do not serve
	 *             or while none of them is reached that way, an address is not host:port, an onion
	 *             address has no proxy, or the chain file is not on the test network - then with
	 *             the file's absolute path in front of the reason
	 * @throws ChainRejected
	 *             when the chain file does not verify, with the file's absolute path in front of
	 *             the library's reason
	 */
	public static SyncedFrom sync(final Path chainFile, final String node, final String proxy)
		throws IOException
	{
		return sync(chainFile, node, proxy, TEST_NETWORK_SEEDS);
	}

	/**
	 * Whether a sync that is given no node has a seed node of the test network to ask
	 *
	 * @param proxy
	 *            host:port of a SOCKS proxy the connections go through; blank for a direct
	 *            connection
	 * @return true when at least one seed node is reached that way
	 */
	static boolean hasASeedNode(final String proxy)
	{
		return !TEST_NETWORK_SEEDS.reachedThrough(isGiven(proxy)).isEmpty();
	}

	private static boolean isGiven(final String proxy)
	{
		return proxy != null && !proxy.isBlank();
	}

	/**
	 * What the user reads about a failed sync: the library's own sentence for what it refuses, and
	 * for anything else the exception itself, which is also logged, because it is a defect
	 *
	 * @param cause
	 *            why the sync failed
	 * @return the reason, in the words of the library where it has them
	 */
	static String reasonOf(final Throwable cause)
	{
		if (cause instanceof IOException || cause instanceof IllegalArgumentException
			|| cause instanceof ChainRejected)
		{
			return cause.getMessage();
		}
		LOGGER.log(Level.WARNING, "a sync failed unexpectedly", cause);
		return String.valueOf(cause);
	}

	static SyncedFrom sync(final Path chainFile, final String node, final String proxy,
		final SeedNodes seeds) throws IOException
	{
		if (chainFile == null || chainFile.toString().isBlank())
		{
			throw new IllegalArgumentException("no chain file was named: pick the file to bring up "
				+ "to the node's tip - one that does not exist yet starts from the node's genesis "
				+ "block");
		}
		if (ChainFiles.isLegacy(chainFile))
		{
			// the sync's first read would migrate a chain file of lethenon 0.5.0 or earlier: it is
			// refused until the person agreed to convert it, and for good when it does not verify
			// (#581)
			ChainFiles.read(chainFile);
		}
		if (node == null || node.isBlank())
		{
			return fromTheSeedNodes(chainFile, proxy, seeds);
		}
		PeerAddress address = PeerAddress.parse(node.trim());
		Outbound outbound = outbound(address, proxy);
		return new SyncedFrom(once(chainFile, address, outbound), address, false);
	}

	/**
	 * No node was named: the seed nodes, for a chain they serve, each in turn until one answers. A
	 * chain of its own is refused before any of them is dialled - they would refuse it, and the
	 * dial would tell them it exists.
	 */
	private static SyncedFrom fromTheSeedNodes(final Path chainFile, final String proxy,
		final SeedNodes seeds) throws IOException
	{
		if (!seeds.serve(new ChainFile(chainFile).read()))
		{
			throw new IllegalArgumentException(chainFile.toAbsolutePath() + ": no node was named, "
				+ "and the test network's seed nodes serve another chain than this file's: give the "
				+ "host and port of a node on this chain, for example 127.0.0.1:18480");
		}
		List<PeerAddress> addresses = seeds.reachedThrough(isGiven(proxy));
		if (addresses.isEmpty())
		{
			throw new IllegalArgumentException("no node was named, and the test network has no "
				+ "seed node " + (isGiven(proxy) ? "" : "that is reached without Tor ")
				+ "at present: give the host and port of a node you trust, for example "
				+ "127.0.0.1:18480");
		}
		List<String> reasons = new ArrayList<>();
		for (PeerAddress seed : addresses)
		{
			try
			{
				return new SyncedFrom(once(chainFile, seed, outbound(seed, proxy)), seed, true);
			}
			catch (IOException unanswered)
			{
				reasons.add(unanswered.getMessage());
			}
		}
		throw new IOException(
			"no seed node of the test network answered: " + String.join("; ", reasons));
	}

	/**
	 * {@link Sync#once}, with the file's absolute path in front of a refusal of the chain file, as
	 * {@link ChainReplaySupport#replay} does for the other tools of the plugin: the library's
	 * reason cannot name the file it read, and since lethenon 0.4.0 refuses every chain an earlier
	 * version wrote, the file is what the reader needs to know (#535)
	 *
	 * @param chainFile
	 *            the chain file
	 * @param address
	 *            the node
	 * @param outbound
	 *            how the connections leave this machine
	 * @return what the sync did
	 * @throws IOException
	 *             as {@link Sync#once}
	 */
	private static Sync.Synced once(final Path chainFile, final PeerAddress address,
		final Outbound outbound) throws IOException
	{
		try
		{
			return Sync.once(new ChainFile(chainFile), address, WITHIN, outbound);
		}
		catch (ChainRejected refused)
		{
			throw new ChainRejected(chainFile.toAbsolutePath() + ": " + refused.getMessage());
		}
		catch (IllegalArgumentException notOnTheTestNetwork)
		{
			throw new IllegalArgumentException(
				chainFile.toAbsolutePath() + ": " + notOnTheTestNetwork.getMessage(),
				notOnTheTestNetwork);
		}
	}

	/**
	 * How the connections leave this machine. The library refuses an onion address without a proxy
	 * as well, but in the words of its command line, naming an option this window does not have
	 * (lethenon#135), so the refusal is made here first.
	 */
	private static Outbound outbound(final PeerAddress address, final String proxy)
	{
		if (!isGiven(proxy))
		{
			if (address.isOnion())
			{
				throw new IllegalArgumentException("the onion address " + address + " is reached "
					+ "only through Tor: give Tor's SOCKS proxy, usually 127.0.0.1:9050");
			}
			return Outbound.DIRECT;
		}
		try
		{
			return Outbound.through(PeerAddress.parse(proxy.trim()));
		}
		catch (IllegalArgumentException notAnAddress)
		{
			throw new IllegalArgumentException("the SOCKS proxy is host:port, for Tor usually "
				+ "127.0.0.1:9050, not '" + proxy.trim() + "'", notAnAddress);
		}
	}
}
