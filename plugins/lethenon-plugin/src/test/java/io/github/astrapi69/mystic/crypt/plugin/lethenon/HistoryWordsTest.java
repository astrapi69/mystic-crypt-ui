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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.astrapi69.lethenon.Amount;
import io.github.astrapi69.lethenon.Bytes;
import io.github.astrapi69.lethenon.WalletHistory;
import io.github.astrapi69.lethenon.WalletHistory.Direction;
import io.github.astrapi69.lethenon.WalletHistory.Kind;
import io.github.astrapi69.lethenon.WalletHistory.Movement;

/**
 * The lines of the history window in both languages (#604), read with a clock of the test's own: 29
 * December 2026, 14:05 UTC
 */
class HistoryWordsTest
{

	private static final Clock NOW = Clock.fixed(Instant.parse("2026-12-29T14:05:00Z"),
		ZoneOffset.UTC);

	private static final long TODAY = Instant.parse("2026-12-29T09:30:00Z").toEpochMilli();

	private static final String ACCOUNT = "tleth1:0123456789abcdef0123456789abcdef";

	/** The account as the table shows it: by its end, since the beginning is the same for all */
	private static final String IN_THE_TABLE = "tleth1:\u2026456789abcdef";

	private static final ChainReplayReport REPLAY = new ChainReplayReport(1, 0, 0, Amount.ZERO,
		Amount.ZERO, "summary");

	/**
	 * One line of the table
	 *
	 * @param situation
	 *            what happened, in words
	 * @param row
	 *            the line
	 * @param english
	 *            the seven cells in English
	 * @param german
	 *            the seven cells in German
	 */
	record Line(String situation, HistoryRow row, List<String> english, List<String> german) {
		@Override
		public String toString()
		{
			return situation;
		}
	}

	private static HistoryRow row(final long height, final Direction direction, final Kind kind,
		final String amount, final String fee, final String otherAccount, final String memo)
	{
		return new HistoryRow(new Movement(height,
			height == WalletHistory.WAITING ? WalletHistory.WAITING : TODAY, direction, kind,
			Amount.parseLeth(amount), Amount.parseLeth(fee), Bytes.of(new byte[] { 1 }), memo),
			otherAccount, 0L);
	}

	static Stream<Line> lines()
	{
		return Stream.of(
			new Line("a transfer that came in",
				row(1234L, Direction.IN, Kind.TRANSFER, "3", "0", ACCOUNT, "thanks"),
				List.of("today 09:30", "1,234", "received on your account", "+3.00000000 LETH", "",
					IN_THE_TABLE, "thanks"),
				List.of("heute 09:30", "1.234", "auf deinem Konto erhalten", "+3,00000000 LETH", "",
					IN_THE_TABLE, "thanks")),
			new Line("a payment to the address that came in",
				row(2L, Direction.IN, Kind.ONE_TIME_PAYMENT, "5", "0", ACCOUNT, ""),
				List.of("today 09:30", "2", "received at your address", "+5.00000000 LETH", "",
					IN_THE_TABLE, ""),
				List.of("heute 09:30", "2", "an deiner Adresse erhalten", "+5,00000000 LETH", "",
					IN_THE_TABLE, "")),
			new Line("a mined block", row(3L, Direction.IN, Kind.BLOCK_REWARD, "95", "0", "", ""),
				List.of("today 09:30", "3", "block mined", "+95.00000000 LETH", "",
					"the mining pool", ""),
				List.of("heute 09:30", "3", "Block geschürft", "+95,00000000 LETH", "",
					"der Topf für das Schürfen", "")),
			new Line("a transfer to an account that waits",
				row(WalletHistory.WAITING, Direction.OUT, Kind.TRANSFER, "1", "0.1", ACCOUNT,
					"the rent"),
				List.of("waits for a block", "", "sent to an account", "-1.00000000 LETH",
					"0.10000000 LETH", IN_THE_TABLE, "the rent"),
				List.of("wartet auf einen Block", "", "an ein Konto gesendet", "-1,00000000 LETH",
					"0,10000000 LETH", IN_THE_TABLE, "the rent")),
			new Line("a payment to an address",
				row(4L, Direction.OUT, Kind.ONE_TIME_PAYMENT, "0.5", "0", "", ""),
				List.of("today 09:30", "4", "sent to an address", "-0.50000000 LETH",
					"0.00000000 LETH", "a private address", ""),
				List.of("heute 09:30", "4", "an eine Adresse gesendet", "-0,50000000 LETH",
					"0,00000000 LETH", "eine private Adresse", "")),
			new Line("a transfer between the two accounts",
				row(5L, Direction.WITHIN, Kind.TRANSFER, "1", "0.1", "", ""),
				List.of("today 09:30", "5", "between your accounts", "1.00000000 LETH",
					"0.10000000 LETH", "your own wallet", ""),
				List.of("heute 09:30", "5", "zwischen deinen Konten", "1,00000000 LETH",
					"0,10000000 LETH", "deine eigene Wallet", "")),
			new Line("a payment to the wallet's own address",
				row(6L, Direction.WITHIN, Kind.ONE_TIME_PAYMENT, "1", "0.1", "", ""),
				List.of("today 09:30", "6", "sent to your own address", "1.00000000 LETH",
					"0.10000000 LETH", "your own wallet", ""),
				List.of("heute 09:30", "6", "an deine Adresse gesendet", "1,00000000 LETH",
					"0,10000000 LETH", "deine eigene Wallet", "")),
			new Line("a sweep", row(7L, Direction.WITHIN, Kind.SWEEP, "4.9", "0.1", "", ""),
				List.of("today 09:30", "7", "swept onto your account", "4.90000000 LETH",
					"0.10000000 LETH", "your own wallet", ""),
				List.of("heute 09:30", "7", "auf dein Konto eingesammelt", "4,90000000 LETH",
					"0,10000000 LETH", "deine eigene Wallet", "")));
	}

	private static HistoryTableModel tableOf(final Locale locale, final HistoryRow... rows)
	{
		HistoryTableModel model = new HistoryTableModel(locale, NOW);
		model.setData(List.of(rows));
		return model;
	}

	private static List<String> cellsOf(final HistoryTableModel model)
	{
		return IntStream.range(0, model.getColumnCount())
			.mapToObj(column -> String.valueOf(model.getValueAt(0, column))).toList();
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("lines")
	@DisplayName("a line of the table says what happened in both languages")
	void aLine_saysWhatHappened_inBothLanguages(final Line line)
	{
		assertEquals(line.english(), cellsOf(tableOf(Locale.ENGLISH, line.row())));
		assertEquals(line.german(), cellsOf(tableOf(Locale.GERMAN, line.row())));
	}

	@Test
	@DisplayName("seven named columns in both languages, none of them editable")
	void columns_areNamedAndReadOnly()
	{
		HistoryTableModel english = tableOf(Locale.ENGLISH,
			lines().findFirst().orElseThrow().row());
		HistoryTableModel german = tableOf(Locale.GERMAN);

		assertEquals(List.of("When", "Block", "What", "Amount", "Fee", "Other side", "Note"),
			IntStream.range(0, english.getColumnCount()).mapToObj(english::getColumnName).toList());
		assertEquals(List.of("Wann", "Block", "Was", "Betrag", "Gebühr", "Gegenseite", "Notiz"),
			IntStream.range(0, german.getColumnCount()).mapToObj(german::getColumnName).toList());
		for (int column = 0; column < english.getColumnCount(); column++)
		{
			assertFalse(english.isCellEditable(0, column), english.getColumnName(column));
		}
	}

	@Test
	@DisplayName("the table tells two accounts of the same kind apart, whose first 24 characters are the same")
	void theTable_tellsTwoAccountsApart()
	{
		String sameBeginning = "tleth1:302a300506032b6570032100";
		String first = sameBeginning + "11".repeat(32) + "aaaa1111";
		String second = sameBeginning + "22".repeat(32) + "bbbb2222";

		assertEquals("tleth1:\u20261111aaaa1111", otherSideInTheTable(first));
		assertEquals("tleth1:\u20262222bbbb2222", otherSideInTheTable(second));
		assertEquals("tleth1:0123", otherSideInTheTable("tleth1:0123"),
			"what is short stays as it is");
	}

	private static String otherSideInTheTable(final String account)
	{
		return String.valueOf(
			tableOf(Locale.ENGLISH, row(1L, Direction.OUT, Kind.TRANSFER, "1", "0", account, ""))
				.getValueAt(0, HistoryTableModel.OTHER_SIDE));
	}

	@Test
	@DisplayName("a long account is shortened, so the field below the table stays readable")
	void aLongAccount_isShortened()
	{
		String account = "tleth1:" + "0123456789abcdef".repeat(16);
		HistoryRow row = row(1L, Direction.OUT, Kind.TRANSFER, "1", "0", account, "");

		assertEquals(LongValues.shortened(account, Locale.ENGLISH),
			HistoryWords.otherSide(row, Locale.ENGLISH));
	}

	static Stream<Arguments> depths()
	{
		return Stream.of(
			Arguments.of("in the last block", 1234L, 0L, "block 1,234, the last one of your chain",
				"Block 1.234, der letzte deiner Kette"),
			Arguments.of("one block on top", 2L, 1L, "block 2, 1 block lies on top of it",
				"Block 2, darüber liegt 1 Block"),
			Arguments.of("many blocks on top", 2L, 4321L, "block 2, 4,321 blocks lie on top of it",
				"Block 2, darüber liegen 4.321 Blöcke"),
			Arguments.of("waiting", WalletHistory.WAITING, 0L, "waits for a block",
				"wartet auf einen Block"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("depths")
	@DisplayName("the depth of a movement: its block and how many lie on top of it (#921)")
	void theDepth_isSaidInBothLanguages(final String situation, final long height,
		final long blocksOnTop, final String english, final String german)
	{
		HistoryRow row = new HistoryRow(
			row(height, Direction.IN, Kind.TRANSFER, "1", "0", ACCOUNT, "").movement(), ACCOUNT,
			blocksOnTop);

		assertEquals(english, HistoryWords.depth(row, Locale.ENGLISH), situation);
		assertEquals(german, HistoryWords.depth(row, Locale.GERMAN), situation);
	}

	@Test
	@DisplayName("a note somebody else wrote stays on one line, and what a screen would act on is a question mark")
	void aNote_isOneLine_withoutControlCharacters()
	{
		HistoryRow row = row(1L, Direction.IN, Kind.TRANSFER, "1", "0", ACCOUNT,
			"one\r\ntwo\nthree\tfour \u202Eevif\u0007");

		assertEquals("one two three four ?evif?", HistoryWords.note(row.movement()));
	}

	static Stream<Arguments> answers()
	{
		HistoryRow in = row(1L, Direction.IN, Kind.TRANSFER, "3", "0", ACCOUNT, "");
		HistoryRow out = row(2L, Direction.OUT, Kind.TRANSFER, "1", "0.1", ACCOUNT, "");
		HistoryRow waits = row(WalletHistory.WAITING, Direction.OUT, Kind.TRANSFER, "1", "0.1",
			ACCOUNT, "");
		return Stream.of(
			Arguments.of("nothing moved", reading("0", "0"),
				"Nothing has moved in this wallet on this chain yet.",
				"In dieser Wallet hat sich auf dieser Kette noch nichts bewegt."),
			Arguments.of("one movement", reading("3", "0", in),
				"3.00000000 LETH came in and 0.00000000 LETH went out, in 1 movement.",
				"3,00000000 LETH kamen herein und 0,00000000 LETH gingen hinaus, in 1 Bewegung."),
			Arguments.of("two movements and one that waits", reading("3", "1.1", waits, out, in),
				"3.00000000 LETH came in and 1.10000000 LETH went out, in 2 movements. 1 transfer "
					+ "waits for a block.",
				"3,00000000 LETH kamen herein und 1,10000000 LETH gingen hinaus, in 2 Bewegungen. "
					+ "1 Überweisung wartet auf einen Block."),
			Arguments.of("only what waits", reading("0", "0", waits, waits),
				"2 transfers wait for a block.", "2 Überweisungen warten auf einen Block."));
	}

	private static HistoryReading reading(final String received, final String spent,
		final HistoryRow... rows)
	{
		return new HistoryReading(List.of(rows), Amount.parseLeth(received),
			Amount.parseLeth(spent), REPLAY);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("answers")
	@DisplayName("one sentence answers what the window was opened for")
	void theAnswer_isOneSentence(final String situation, final HistoryReading history,
		final String english, final String german)
	{
		assertEquals(english, HistoryWords.answer(history, Locale.ENGLISH), situation);
		assertEquals(german, HistoryWords.answer(history, Locale.GERMAN), situation);
	}
}
