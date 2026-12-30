import java.awt.Frame;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;

import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.SwingUtilities;

import io.github.astrapi69.mystic.crypt.ui.screen.ScreenPlacement;
import io.github.astrapi69.mystic.crypt.ui.screen.WindowStateMenu;
import io.github.astrapi69.mystic.crypt.ui.screen.WindowStateSupport;

/** Opens a window as the application does today or as proposed, restores it and says what became of it */
public class RestoreProbe
{
	static JFrame frame;
	static JMenu menu;

	public static void main(String[] args) throws Exception
	{
		String opened = args[0];
		String restored = args[1];
		int screenNumber = Integer.parseInt(args[2]);
		System.out.println("== opened " + opened + ", restored by " + restored + ", screen " + screenNumber);
		on(() -> {
			frame = new JFrame("RestoreProbe");
			menu = WindowStateMenu.createFor(frame);
			JMenuBar bar = new JMenuBar();
			bar.add(menu);
			frame.setJMenuBar(bar);
			GraphicsConfiguration screen = GraphicsEnvironment.getLocalGraphicsEnvironment()
				.getScreenDevices()[screenNumber].getDefaultConfiguration();
			Rectangle usable = ScreenPlacement.usableBoundsOf(screen);
			System.out.println("usable " + usable + ", MAXIMIZED_BOTH supported "
				+ Toolkit.getDefaultToolkit().isFrameStateSupported(Frame.MAXIMIZED_BOTH));
			switch (opened)
			{
				case "filled" -> ScreenPlacement.fillScreen(frame, screen);
				case "early" -> {
					frame.setBounds(WindowStateSupport.restoredBounds(null, usable));
					frame.setExtendedState(Frame.MAXIMIZED_BOTH);
				}
				case "late" -> {
					frame.setBounds(WindowStateSupport.restoredBounds(null, usable));
					frame.addWindowListener(new java.awt.event.WindowAdapter()
					{
						@Override
						public void windowOpened(java.awt.event.WindowEvent event)
						{
							frame.setExtendedState(Frame.MAXIMIZED_BOTH);
						}
					});
				}
				default -> throw new IllegalArgumentException(opened);
			}
			long start = System.nanoTime();
			frame.addWindowStateListener(event -> System.out.println("  event " + ms(start) + " state "
				+ event.getOldState() + " to " + event.getNewState() + " bounds " + frame.getBounds()));
			frame.setVisible(true);
			return null;
		});
		Thread.sleep(3000);
		tell("after the start");
		on(() -> {
			switch (restored)
			{
				case "menu" -> menu.getItem(2).doClick();
				case "state" -> frame.setExtendedState(Frame.NORMAL);
				case "old" -> {
					Rectangle bounds = WindowStateSupport.restoredBounds(null,
						ScreenPlacement.usableBoundsOf(frame.getGraphicsConfiguration()));
					frame.setExtendedState(Frame.NORMAL);
					frame.setBounds(bounds);
				}
				default -> throw new IllegalArgumentException(restored);
			}
			return null;
		});
		for (int wait : new int[] { 200, 2000 })
		{
			Thread.sleep(wait);
			tell("restored, " + wait + " ms later");
		}
		System.exit(0);
	}

	static long ms(long start)
	{
		return (System.nanoTime() - start) / 1_000_000;
	}

	static void tell(String when) throws Exception
	{
		System.out.println(when + ": java state " + on(() -> frame.getExtendedState()) + " bounds "
			+ on(() -> frame.getBounds()) + " fills "
			+ on(() -> WindowStateSupport.fillsUsableArea(frame.getBounds(),
				ScreenPlacement.usableBoundsOf(frame.getGraphicsConfiguration())))
			+ " | X11 " + run("xprop -name RestoreProbe _NET_WM_STATE") + " "
			+ run("xwininfo -name RestoreProbe | grep -E 'Absolute|Width|Height' | tr -s ' ' | tr '\\n' ' '"));
	}

	static String run(String command) throws Exception
	{
		Process process = new ProcessBuilder("bash", "-c", command).redirectErrorStream(true).start();
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream())))
		{
			return String.join(" / ", reader.lines().toList());
		}
	}

	static <T> T on(Callable<T> work) throws Exception
	{
		FutureTask<T> task = new FutureTask<>(work);
		SwingUtilities.invokeLater(task);
		return task.get();
	}
}
