# Group tasks by project on Android

Add or reconfigure the **Task List** home-screen widget. For multi-project views
(**All tasks**, **Today**, **Upcoming**, **Anytime**, and Custom Lists), turn on
**Group by project** under **Appearance**, select a view, and save. The setting
applies to that widget instance and defaults to off, including for widgets already
on the home screen. Single-project views (**Inbox** and individual projects) do
not group by project. At the shortest supported height the widget still shows its
compact header; make it taller to see the scrollable task list.

Choose **All tasks** to see incomplete tasks from active projects in one
scrollable list, including your Inbox and tasks without a due date. The widget
follows the app's Work or Personal mode when active and excludes projects marked
as standalone lists.

Tap **+** beside a project heading to start a task in that project. The main
**+** in **All tasks** starts in your configured Inbox. To keep the Project chip
visible in Quick Add, pin it in **Settings → Input → Quick add**.

The selected view supplies the filters. Grouped mode displays open tasks from
active projects, including subprojects. A section disappears when its last
displayed task is completed.

Under **Project order**, tap **Reorder**, use the arrows to arrange projects,
and save. Sections are alphabetical until you save a custom order. Newly synced
projects appear after your saved projects in alphabetical order and can be moved
the next time you edit the widget. Subprojects display their parent path in the
reorder list, and projects with identical names remain separate.

Use **Sort tasks within projects** to choose due date, priority, title,
newest, oldest, or manual task order. **View order** keeps the selected view's
ordering. Sorting rearranges the tasks in the displayed preview. Each widget has
its own ordering settings.

## Task limit

Most widget views show at most 20 tasks globally. Grouped mode applies the
display cap after filtering out completed tasks and inactive projects, and shows
a `Showing X of Y tasks` footer when truncated. In those views, a project appears
once one of its tasks falls within the first 20 eligible results. The count row
opens the app using the widget's existing title navigation behavior.

**All tasks** raises the cap to 100 tasks to stay safely within Android's
RemoteViews Binder transaction limits, and shows the same `Showing X of Y tasks`
footer when more than 100 tasks match.
