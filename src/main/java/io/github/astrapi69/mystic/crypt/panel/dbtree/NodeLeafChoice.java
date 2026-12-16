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
package io.github.astrapi69.mystic.crypt.panel.dbtree;

/**
 * The rule for the "Is leaf" choice of the node edit dialog: a node may be a leaf only while it has
 * no children. No Swing types, so the rule is tested without a display.
 */
public final class NodeLeafChoice
{

	private NodeLeafChoice()
	{
	}

	/**
	 * The leaf state a node has after an edit asked for the given one
	 *
	 * @param requestedLeaf
	 *            what the dialog asked for
	 * @param childCount
	 *            how many children the node has
	 * @return true only when a leaf was asked for and the node has no children
	 */
	public static boolean leafAfterEdit(final boolean requestedLeaf, final int childCount)
	{
		return requestedLeaf && childCount == 0;
	}

	/**
	 * Whether an edit asked for a leaf that the node may not become
	 *
	 * @param requestedLeaf
	 *            what the dialog asked for
	 * @param childCount
	 *            how many children the node has
	 * @return true when a leaf was asked for and the node has children
	 */
	public static boolean isRefused(final boolean requestedLeaf, final int childCount)
	{
		return requestedLeaf && childCount > 0;
	}
}
