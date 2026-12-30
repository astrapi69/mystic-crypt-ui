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

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;

import io.github.astrapi69.lethenon.WalletHistory.Direction;
import io.github.astrapi69.lethenon.WalletHistory.Kind;
import io.github.astrapi69.lethenon.WalletHistory.Movement;
import io.github.astrapi69.mystic.crypt.text.PrintableText;

/**
 * The words the history window says a movement with, in the language of the window (#604)
 */
final class HistoryWords
{

	private HistoryWords()
	{
	}

	/**
	 * When the movement got into a block, as {@link ChainCurrency#when} says it, or that it waits
	 *
	 * @param movement
	 *            the movement
	 * @param clock
	 *            the time and the zone the window is read in
	 * @param locale
	 *            the language of the window
	 * @return e.g. "today 14:05" or "waits for a block"
	 */
	static String when(final Movement movement, final Clock clock, final Locale locale)
	{
		return movement.waiting()
			? text("lethenon.history.waits", "waits for a block", locale)
			: ChainCurrency.when(Instant.ofEpochMilli(movement.timestamp()), clock.instant(),
				clock.getZone(), locale);
	}

	/**
	 * The number of the movement's block
	 *
	 * @param movement
	 *            the movement
	 * @param locale
	 *            the language of the window
	 * @return the number, empty while the movement waits
	 */
	static String block(final Movement movement, final Locale locale)
	{
		return movement.waiting()
			? ""
			: LethenonMessages.format("lethenon.history.block", "{0,number,integer}", locale,
				movement.height());
	}

	/**
	 * How deep the movement lies in the chain (#921): its block, and how many lie on top of it
	 *
	 * @param row
	 *            the line of the history
	 * @param locale
	 *            the language of the window
	 * @return e.g. "block 2, 1 block lies on top of it", or that the movement waits
	 */
	static String depth(final HistoryRow row, final Locale locale)
	{
		return row.movement().waiting()
			? text("lethenon.history.waits", "waits for a block", locale)
			: LethenonMessages.format("lethenon.history.depth",
				"block {0,number,integer}, {1,choice,0#the last one of your chain|1#1 block lies "
					+ "on top of it|1<{1,number,integer} blocks lie on top of it}",
				locale, row.movement().height(), row.blocksOnTop());
	}

	/**
	 * What happened: which way the money went, and in which form
	 *
	 * @param movement
	 *            the movement
	 * @param locale
	 *            the language of the window
	 * @return e.g. "received" or "swept onto your account"
	 */
	static String what(final Movement movement, final Locale locale)
	{
		return switch (movement.kind())
		{
			case BLOCK_REWARD -> text("lethenon.history.what.reward", "block mined", locale);
			case SWEEP -> text("lethenon.history.what.sweep", "swept onto your account", locale);
			case TRANSFER -> switch (movement.direction())
				{
					case IN -> text("lethenon.history.what.in", "received on your account", locale);
					case OUT -> text("lethenon.history.what.out", "sent to an account", locale);
					case WITHIN -> text("lethenon.history.what.within", "between your accounts",
						locale);
				};
			case ONE_TIME_PAYMENT -> switch (movement.direction())
				{
					case IN -> text("lethenon.history.what.in.address", "received at your address",
						locale);
					case OUT -> text("lethenon.history.what.out.address", "sent to an address",
						locale);
					case WITHIN -> text("lethenon.history.what.within.address",
						"sent to your own address", locale);
				};
		};
	}

	/**
	 * What the movement carried, with its sign: + for what came in, - for what went out, none for
	 * what stayed in the wallet
	 *
	 * @param movement
	 *            the movement
	 * @param locale
	 *            the language of the window
	 * @return e.g. "+3.00000000 LETH"
	 */
	static String amount(final Movement movement, final Locale locale)
	{
		String sign = switch (movement.direction())
		{
			case IN -> "+";
			case OUT -> "-";
			case WITHIN -> "";
		};
		return sign + LethAmounts.format(movement.amount(), locale);
	}

	/**
	 * What the wallet paid to whoever mined the block
	 *
	 * @param movement
	 *            the movement
	 * @param locale
	 *            the language of the window
	 * @return the fee, empty for money that came in: somebody else paid it
	 */
	static String fee(final Movement movement, final Locale locale)
	{
		return movement.direction() == Direction.IN
			? ""
			: LethAmounts.format(movement.fee(), locale);
	}

	/**
	 * Who is on the other side: the account, or what stands there instead of one
	 *
	 * @param row
	 *            the line of the history
	 * @param locale
	 *            the language of the window
	 * @return the account, shortened when it is too long to read, or the words for it
	 */
	static String otherSide(final HistoryRow row, final Locale locale)
	{
		return row.otherAccount().isEmpty()
			? withoutAnAccount(row, locale)
			: LongValues.shortened(row.otherAccount(), locale);
	}

	/**
	 * The same in a cell of the table: the account by its end, which tells two accounts apart
	 *
	 * @param row
	 *            the line of the history
	 * @param locale
	 *            the language of the window
	 * @return the end of the account, or the words for what stands there instead of one
	 */
	static String otherSideInTheTable(final HistoryRow row, final Locale locale)
	{
		return row.otherAccount().isEmpty()
			? withoutAnAccount(row, locale)
			: LongValues.endOf(row.otherAccount());
	}

	private static String withoutAnAccount(final HistoryRow row, final Locale locale)
	{
		if (row.movement().direction() == Direction.WITHIN)
		{
			return text("lethenon.history.other.own", "your own wallet", locale);
		}
		return row.movement().kind() == Kind.BLOCK_REWARD
			? text("lethenon.history.other.pool", "the mining pool", locale)
			: text("lethenon.history.other.address", "a private address", locale);
	}

	/**
	 * The note signed with the transfer. Somebody else wrote it, so what a text component would act
	 * on instead of showing becomes {@code ?}
	 *
	 * @param movement
	 *            the movement
	 * @return the note, on one line
	 */
	static String note(final Movement movement)
	{
		return note(movement.memo());
	}

	/**
	 * A transfer's note on one line, without what a text component would act on
	 *
	 * @param memo
	 *            the note as it was signed
	 * @return the note to show
	 */
	static String note(final String memo)
	{
		return PrintableText.neutralize(memo.replaceAll("\\R|\\t", " "));
	}

	/**
	 * The sentence that answers what the window was opened for (#604, rule 1)
	 *
	 * @param reading
	 *            the history
	 * @param locale
	 *            the language of the window
	 * @return what came in and what went out, and what waits for a block apart from it
	 */
	static String answer(final HistoryReading reading, final Locale locale)
	{
		if (reading.rows().isEmpty())
		{
			return text("lethenon.history.answer.none",
				"Nothing has moved in this wallet on this chain yet.", locale);
		}
		String waiting = LethenonMessages.format("lethenon.history.answer.waiting",
			"{0,choice,1#1 transfer waits|1<{0,number,integer} transfers wait} for a block.",
			locale, reading.waiting());
		if (reading.inBlocks() == 0)
		{
			return waiting;
		}
		String moved = LethenonMessages.format("lethenon.history.answer",
			"{0} came in and {1} went out, in {2,choice,1#1 movement|1<{2,number,integer} movements}.",
			locale, LethAmounts.format(reading.received(), locale),
			LethAmounts.format(reading.spent(), locale), reading.inBlocks());
		return reading.waiting() == 0 ? moved : moved + " " + waiting;
	}

	private static String text(final String key, final String defaultValue, final Locale locale)
	{
		return LethenonMessages.getString(key, defaultValue, locale);
	}
}
