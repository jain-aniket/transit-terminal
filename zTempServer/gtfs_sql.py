import sqlite3
import pandas as pd
import zipfile
import os
import io

def load_gtfs_to_db(gtfs_zip_path: str, db_path: str):
    """
    Parses a GTFS zip file and loads its contents into an SQLite database.
    Each .txt file in the GTFS archive becomes a table in the database.

    Args:
        gtfs_zip_path (str): The file path to the GTFS .zip archive.
        db_path (str): The file path for the output SQLite database.
    """
    # List of files to look for in the GTFS zip, based on the specification
    gtfs_files = [
        "agency.txt","areas.txt","booking_rules.txt","calendar.txt",
        "calendar_attributes.txt","calendar_dates.txt","directions.txt",
        "fare_attributes.txt","fare_rider_categories.txt","fare_rules.txt",
        "farezone_attributes.txt","feed_info.txt","frequencies.txt",
        "linked_datasets.txt","location_groups.txt","rider_categories.txt",
        "routes.txt","runcut.txt","shapes.txt","stop_attributes.txt",
        "stop_times.txt","stops.txt","timetable_stop_order.txt","timetables.txt",
        "transfers.txt","trips.txt"
    ]

    conn = None  # Initialize connection to None
    
    try:
        # Establish a connection to the SQLite database
        conn = sqlite3.connect(db_path)
        print(f"Successfully connected to database at {db_path}")

        # Open the GTFS zip file
        with zipfile.ZipFile(gtfs_zip_path, 'r') as z:
            # Get the list of actual files in the zip archive
            files_in_zip = z.namelist()
            print(f"Files found in zip: {files_in_zip}")

            for filename in gtfs_files:
                if filename in files_in_zip:
                    table_name = os.path.splitext(filename)[0] # e.g., 'agency.txt' -> 'agency'
                    print(f"Processing {filename} -> table '{table_name}'...")
                    
                    try:
                        # Read the file directly from the zip into a pandas DataFrame
                        # We read all columns as strings to avoid type inference issues (e.g., IDs becoming numbers)
                        with z.open(filename) as f:
                            # Use io.TextIOWrapper to decode the file with UTF-8, handling BOM if present
                            # Some GTFS files are UTF-8 with BOM, which can cause parsing issues
                            text_stream = io.TextIOWrapper(f, encoding='utf-8-sig')
                            df = pd.read_csv(text_stream, dtype=str, keep_default_na=False, na_values={''})

                        if not df.empty:
                            # Use the DataFrame to create a table in the database
                            # if_exists='replace' will drop the table if it already exists.
                            # Use 'append' if you want to add to an existing table.
                            df.to_sql(table_name, conn, if_exists='replace', index=False)
                            print(f"  ...Successfully loaded {len(df)} records into '{table_name}'.")
                        else:
                            print(f"  ...{filename} is empty, skipping.")
                    
                    except Exception as e:
                        print(f"  ...Error processing {filename}: {e}")
                else:
                    # Optional: Inform about missing files
                    # print(f"File {filename} not found in the archive.")
                    pass

    except sqlite3.Error as e:
        print(f"Database error: {e}")
    except FileNotFoundError:
        print(f"Error: GTFS zip file not found at {gtfs_zip_path}")
    except Exception as e:
        print(f"An unexpected error occurred: {e}")
    finally:
        # Ensure the database connection is closed
        if conn:
            conn.close()
            print("Database connection closed.")


if __name__ == "__main__":
    gtfs_source_zip = 'sample.zip'  # The name of your GTFS zip file
    database_file = 'gtfs_database.db' # The name of the database file to be created

    # Check if the source file exists before running
    if os.path.exists(gtfs_source_zip):
        print("Starting GTFS to SQLite conversion...")
        load_gtfs_to_db(gtfs_source_zip, database_file)
        print("\nConversion complete.")