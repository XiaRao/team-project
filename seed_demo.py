#!/usr/bin/env python3
"""Add a Canadian demo account and 50 tasks to the existing planner database.

Run from the repository root with Python 3 (standard library only), with the app closed:
    python3 seed_demo.py
    python3 seed_demo.py --walkthrough-date 2026-12-04

Login: username 'demo', empty password. The default database is planner.db in
.student-task-planner beside this script; PLANNER_DATABASE is intentionally not
used. --database PATH can target another initialized planner database.

Relative deadlines default to December 4, 2026. Seed once for the December 4-7
walkthrough: every day has incomplete overdue, due-today, due-tomorrow, and later
tasks. --walkthrough-date shifts that four-day window for another demo. Due-today
tasks are OVERDUE in the app; due-tomorrow tasks show URGENT. Completed tasks stay
in the editing list and are excluded from monitoring. Ties, fractional hours,
near-complete tasks, and all difficulty levels exercise the different rankings.

Holiday examples use July 1 and December 25 in the reference year, and January 1
in the next year. In the December window, the overdue Canada Day task appears
in every monitoring mode. Holiday warnings still use the app's normal API/cache;
this script does not change holiday data or require network access.

An existing 'demo' account causes a successful skip, even if its tasks were edited
or deleted during a previous walkthrough. No existing account or task is replaced.
The new account, its tasks, and the user/task counters are saved atomically.
After running, the database change can be committed with the team's usual Git
workflow. This script does not run Git commands.
"""

import argparse
from contextlib import closing
from datetime import date, timedelta
from pathlib import Path
import sqlite3
import sys


DEFAULT_DATABASE = Path(__file__).resolve().parent / ".student-task-planner" / "planner.db"
DEFAULT_WALKTHROUGH_DATE = date(2026, 12, 4)
DEMO_USERNAME = "demo"
MAX_JAVA_INT = 2_147_483_647


def build_tasks(reference_date):
    """Return title, description, ISO deadline, hours, progress, and difficulty."""
    def due(offset):
        return (reference_date + timedelta(days=offset)).isoformat()

    return [
        # Overdue work, with different deadlines and remaining workloads.
        ("ENG100 Essay revision", "Revise the thesis and incorporate seminar feedback.",
         due(-14), 12.0, 80, "AVERAGE"),
        ("MAT137 Proof assignment", "Complete the induction and contradiction proofs.",
         due(-5), 8.0, 50, "DIFFICULT"),
        ("PHY131 Lab report", "Finish uncertainty analysis and label the graphs.",
         due(-2), 6.0, 90, "AVERAGE"),
        ("CSC207 Bug triage", "Reproduce the remaining planner bugs and record findings.",
         due(-1), 1.5, 0, "EASY"),
        # Two incomplete tasks on every date from the reference day through +4.
        # This preserves today/tomorrow examples throughout the four-day window.
        ("CSC207 UML review", "Check entity relationships before the team meeting.",
         due(0), 4.0, 75, "AVERAGE"),
        ("HIS101 Bibliography", "Add page references and check the citation format.",
         due(0), 2.0, 0, "EASY"),
        ("MAT137 Integration practice", "Solve the mixed integration practice problems.",
         due(1), 5.0, 20, "DIFFICULT"),
        ("BIO120 Diagram labels", "Label cell structures and review their functions.",
         due(1), 1.5, 0, "EASY"),
        ("CSC207 Refactor planner use cases", "Finish separating persistence from business rules.",
         due(2), 12.0, 75, "DIFFICULT"),
        ("ECO101 Elasticity worksheet", "Calculate elasticities and explain the results.",
         due(2), 4.0, 50, "AVERAGE"),
        ("STA130 Inference assignment", "Choose tests and justify the statistical conclusions.",
         due(3), 8.0, 0, "DIFFICULT"),
        ("FRE100 Oral practice", "Rehearse the short presentation with a study partner.",
         due(3), 2.0, 50, "EASY"),
        ("CSC207 Demo rehearsal", "Practise login, editing, ranking, and the presentation.",
         due(4), 3.0, 10, "AVERAGE"),
        ("CHM135 Safety quiz", "Review the lab safety checklist and answer the quiz.",
         due(4), 0.5, 0, "EASY"),
        # Later work makes selection by difficulty/workload differ from due date.
        ("CSC207 Team retrospective", "Write a short reflection on team responsibilities.",
         due(5), 2.0, 0, "EASY"),
        ("PHY131 Motion simulation", "Model motion with drag and compare numerical results.",
         due(5), 16.0, 50, "DIFFICULT"),
        ("MAT137 Final exam preparation", "Review proofs and complete two timed practice exams.",
         due(6), 40.0, 10, "DIFFICULT"),
        ("PSY100 Memory flashcards", "Build flashcards for the learning and memory chapters.",
         due(6), 3.0, 25, "EASY"),
        ("ECO101 Policy brief", "Compare the effects of two proposed policy changes.",
         due(7), 10.0, 40, "AVERAGE"),
        ("ENG100 Seminar reading", "Annotate the assigned chapter and prepare questions.",
         due(7), 2.5, 60, "EASY"),
        ("CSC148 Algorithm benchmark", "Measure runtime growth and explain the tradeoffs.",
         due(8), 24.0, 0, "DIFFICULT"),
        ("BIO120 Genetics review", "Work through inheritance and probability exercises.",
         due(8), 6.0, 33, "AVERAGE"),
        ("STA130 Data visualization", "Compare chart choices and improve the plot captions.",
         due(9), 8.0, 75, "AVERAGE"),
        ("PHL100 Argument outline", "State the premises and address a counterargument.",
         due(9), 4.0, 50, "AVERAGE"),
        ("CHM135 Titration report", "Calculate concentrations and discuss experimental error.",
         due(10), 10.0, 0, "DIFFICULT"),
        ("GGR100 Annotated map", "Add a legend and explain the spatial patterns.",
         due(10), 5.0, 20, "AVERAGE"),
        ("CSC207 Accessibility audit", "Check keyboard navigation and readable feedback messages.",
         due(11), 7.0, 0, "AVERAGE"),
        ("MUS100 Listening journal", "Polish the final paragraph about rhythm and texture.",
         due(12), 3.0, 95, "EASY"),
        ("ECO101 Research data cleaning", "Document missing values and prepare the analysis table.",
         due(13), 12.0, 0, "DIFFICULT"),
        ("HIS101 Primary source analysis", "Compare the authors' perspectives using short quotations.",
         due(14), 6.0, 50, "AVERAGE"),
        ("ART100 Portfolio curation", "Select pieces and write the artist statement.",
         due(15), 8.0, 25, "AVERAGE"),
        ("CSC207 Capstone milestone", "Integrate the remaining features and prepare the handoff.",
         due(16), 60.0, 70, "DIFFICULT"),
        ("MAT137 Series problem set", "Test convergence and explain each chosen method.",
         due(18), 12.0, 20, "DIFFICULT"),
        ("BIO120 Research poster", "Design the figures and write a concise methods section.",
         due(21), 18.0, 40, "AVERAGE"),
        ("CSC148 Semester project", "Plan and implement the complete data structures project.",
         due(28), 120.0, 0, "DIFFICULT"),
        ("ENG100 Research proposal", "Choose a research question and evaluate initial sources.",
         due(35), 20.0, 5, "DIFFICULT"),
        # Equal deadline/difficulty/workload: the case-insensitive title breaks ties.
        ("CSC207 Alpha review", "Review the account and task creation walkthrough.",
         due(6), 2.0, 0, "AVERAGE"),
        ("CSC207 beta review", "Review the task editing and monitoring walkthrough.",
         due(6), 2.0, 0, "AVERAGE"),
        # Different exact workloads that display the same rounded value on all four days.
        ("STA130 Rounding exercise A", "Check the first short numerical example.",
         due(8), 1.03, 0, "EASY"),
        ("STA130 Rounding exercise B", "Check the slightly longer numerical example.",
         due(8), 1.04, 0, "EASY"),
        # Completed work remains editable but must never enter monitoring results.
        ("CSC108 Starter exercise", "Submitted and marked; retain for reference.",
         due(-7), 3.0, 100, "EASY"),
        ("HIS101 Reading response", "The completed response has already been uploaded.",
         due(0), 4.0, 100, "AVERAGE"),
        ("PHY131 Lab notebook", "All observations and calculations are signed off.",
         due(2), 6.0, 100, "AVERAGE"),
        ("MAT137 Quiz corrections", "All corrections have been completed and checked.",
         due(9), 2.0, 100, "DIFFICULT"),
        ("BIO120 Field notes", "The final field notes have been submitted.",
         due(28), 5.0, 100, "EASY"),
        # Actual Canadian holiday dates stay on the calendar when the anchor shifts.
        ("Canada Day scholarship draft", "Finish the scholarship draft left over from July 1.",
         date(reference_date.year, 7, 1).isoformat(), 8.0, 50, "AVERAGE"),
        ("Christmas break reading plan", "Prepare the reading plan due on Christmas Day.",
         date(reference_date.year, 12, 25).isoformat(), 16.0, 0, "AVERAGE"),
        ("Christmas capstone upload", "Prepare the final archive before the holiday deadline.",
         date(reference_date.year, 12, 25).isoformat(), 80.0, 20, "DIFFICULT"),
        ("New Year's Day study plan", "Set study goals for the new term and review the calendar.",
         date(reference_date.year + 1, 1, 1).isoformat(), 6.0, 0, "EASY"),
        ("PSY100 Citation touch-up", "Check the last citation in the otherwise complete report.",
         due(30), 0.25, 99, "EASY"),
    ]


def seed_database(database_path, reference_date):
    """Insert one new account transactionally, or return None if it exists."""
    # mode=rw refuses to create a missing/incorrectly targeted database file.
    database_uri = database_path.resolve().as_uri() + "?mode=rw"
    with closing(sqlite3.connect(database_uri, uri=True, timeout=5.0)) as connection:
        connection.execute("PRAGMA foreign_keys = ON")
        with connection:
            # Serialize the duplicate check and ID allocation with other writers.
            connection.execute("BEGIN IMMEDIATE")
            existing = connection.execute(
                "SELECT user_id FROM users WHERE username = ?", (DEMO_USERNAME,)
            ).fetchone()
            if existing is not None:
                return None

            counter = connection.execute(
                "SELECT next_user_id, (SELECT coalesce(max(user_id), 0) FROM users) "
                "FROM app_meta WHERE id = 1"
            ).fetchone()
            if (counter is None or not isinstance(counter[0], int)
                    or not 1 <= counter[0] < MAX_JAVA_INT or counter[0] <= counter[1]):
                raise ValueError("The saved user ID counter is invalid or exhausted; no changes saved.")

            user_id = counter[0]
            tasks = build_tasks(reference_date)
            connection.execute(
                "INSERT INTO users (user_id, username, password, country, next_task_id) "
                "VALUES (?, ?, ?, ?, ?)",
                (user_id, DEMO_USERNAME, "", "CA", len(tasks) + 1),
            )
            connection.executemany(
                "INSERT INTO tasks (user_id, task_id, title, description, deadline, "
                "estimated_hours, progress, difficulty) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                [(user_id, task_id) + task for task_id, task in enumerate(tasks, start=1)],
            )
            updated = connection.execute(
                "UPDATE app_meta SET next_user_id = ? WHERE id = 1 AND next_user_id = ?",
                (user_id + 1, user_id),
            )
            if updated.rowcount != 1:
                raise ValueError("Unable to advance the user ID counter; no changes saved.")
        return user_id


def parse_date(value):
    try:
        reference_date = date.fromisoformat(value)
        # The dataset also uses +35 days and New Year's Day of the next year.
        if reference_date.year == 9999:
            raise ValueError
        return reference_date
    except ValueError:
        raise argparse.ArgumentTypeError("Use a valid YYYY-MM-DD date before year 9999.")


def main():
    parser = argparse.ArgumentParser(
        description="Seed the demo account and 50 tasks; skip if 'demo' already exists.",
        epilog="Close the planner first. Existing accounts, tasks, and holiday data are preserved.",
    )
    parser.add_argument(
        "--database", type=Path, default=DEFAULT_DATABASE,
        help="existing planner database (default: .student-task-planner/planner.db beside this script)",
    )
    parser.add_argument(
        "--walkthrough-date", type=parse_date, default=DEFAULT_WALKTHROUGH_DATE, metavar="YYYY-MM-DD",
        help="start of the four-day walkthrough window (default: 2026-12-04)",
    )
    args = parser.parse_args()
    try:
        user_id = seed_database(args.database, args.walkthrough_date)
    except (sqlite3.Error, ValueError, OverflowError, OSError) as failure:
        print("Demo seed failed: {}".format(failure), file=sys.stderr)
        print("Use an existing initialized planner database; no seed changes were committed.", file=sys.stderr)
        return 1
    if user_id is None:
        print("User 'demo' already exists; skipped without changes.")
        return 0
    print("Created user 'demo' (ID {}) with an empty password, country CA, and 50 tasks.".format(user_id))
    print("Walkthrough window: {} through {}.".format(
        args.walkthrough_date, args.walkthrough_date + timedelta(days=3)))
    print("Database: {}".format(args.database.resolve()))
    return 0


if __name__ == "__main__":
    sys.exit(main())
