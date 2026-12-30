"""A panel of 32 pixels at the top of the first screen, which takes its space off the work area as GNOME's top bar does"""
from Xlib import X, Xatom, display

connection = display.Display()
root = connection.screen().root
panel = root.create_window(0, 0, 1920, 32, 0, connection.screen().root_depth, X.InputOutput, X.CopyFromParent,
                           background_pixel=0, event_mask=X.StructureNotifyMask)


def atom(name):
    return connection.intern_atom(name)


panel.set_wm_name("panel")
panel.change_property(atom("_NET_WM_WINDOW_TYPE"), Xatom.ATOM, 32, [atom("_NET_WM_WINDOW_TYPE_DOCK")])
panel.change_property(atom("_NET_WM_STRUT"), Xatom.CARDINAL, 32, [0, 0, 32, 0])
panel.change_property(atom("_NET_WM_STRUT_PARTIAL"), Xatom.CARDINAL, 32, [0, 0, 32, 0, 0, 0, 0, 0, 0, 1919, 0, 0])
panel.map()
connection.flush()
while True:
    connection.next_event()
