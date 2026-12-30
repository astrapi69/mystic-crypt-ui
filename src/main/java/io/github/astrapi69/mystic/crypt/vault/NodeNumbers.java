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
package io.github.astrapi69.mystic.crypt.vault;

import java.util.Map;
import java.util.Objects;

import io.github.astrapi69.id.generate.LongIdGenerator;
import io.github.astrapi69.mystic.crypt.ApplicationModelBean;

/**
 * The numbers the nodes of a vault's tree are kept under. A new node needs one no other node has:
 * the tree is stored as a map from number to node, which holds one node per number and refuses a
 * second.
 * <p>
 * {@link ApplicationModelBean#getLastId()} names the number handed out last, but it cannot be
 * relied on alone: "Duplicate node" numbered its copies without recording it, so a vault saved
 * after that names a number below the highest in its tree. The tree itself is therefore asked too.
 */
public final class NodeNumbers
{

	private NodeNumbers()
	{
	}

	/**
	 * The generator for the nodes added to this vault: its first number lies above every number in
	 * the tree and above the one recorded as handed out last
	 *
	 * @param applicationModelBean
	 *            the model of the open vault
	 * @return the generator, which starts at 0 for a vault that has no node yet
	 */
	public static LongIdGenerator generatorFor(final ApplicationModelBean applicationModelBean)
	{
		Long highest = highestOf(applicationModelBean);
		return LongIdGenerator.of(highest == null ? 0L : highest + 1);
	}

	/**
	 * The highest number in use: of the nodes in the tree, or the one recorded as handed out last,
	 * whichever is higher
	 *
	 * @param applicationModelBean
	 *            the model of the open vault
	 * @return the number, or null when the vault has no node and none was handed out
	 */
	public static Long highestOf(final ApplicationModelBean applicationModelBean)
	{
		Map<Long, ?> nodesByNumber = applicationModelBean.getRootTreeAsMap();
		Long lastRecorded = applicationModelBean.getLastId();
		if (nodesByNumber == null)
		{
			return lastRecorded;
		}
		return nodesByNumber.keySet().stream().filter(Objects::nonNull).reduce(Long::max)
			.map(highest -> lastRecorded == null ? highest : Long.max(highest, lastRecorded))
			.orElse(lastRecorded);
	}
}
