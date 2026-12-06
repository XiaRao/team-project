package frameworksdrivers.persistence;

import entity.Country;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import usecase.holiday.HolidayCacheDataAccessInterface;

/** Stores complete country-year public-holiday results in SQLite. */
public final class SqliteHolidayCache implements HolidayCacheDataAccessInterface {
  private final SqliteDatabase database;

  /** Creates the holiday cache using the application's SQLite database. */
  public SqliteHolidayCache(SqliteDatabase database) {
    this.database = database;
  }

  @Override
  public Map<Integer, Set<LocalDate>> findCountryYears(Country country, Set<Integer> years) {
    return database.read(connection -> {
      Map<Integer, Set<LocalDate>> found = new LinkedHashMap<>();
      for (int year : years) {
        try (PreparedStatement statement = connection.prepareStatement(
            "SELECT 1 FROM holiday_years WHERE country=? AND year=?")) {
          statement.setString(1, country.name());
          statement.setInt(2, year);
          try (ResultSet rows = statement.executeQuery()) {
            if (rows.next()) {
              found.put(year, new HashSet<>());
            }
          }
        }
        if (!found.containsKey(year)) {
          continue;
        }
        try (PreparedStatement statement = connection.prepareStatement(
            "SELECT date FROM holiday_dates WHERE country=? AND year=?")) {
          statement.setString(1, country.name());
          statement.setInt(2, year);
          try (ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
              LocalDate date = LocalDate.parse(rows.getString(1));
              if (date.getYear() != year) {
                throw new SQLException("Invalid cached holiday year");
              }
              found.get(year).add(date);
            }
          }
        }
      }
      return found;
    });
  }

  @Override
  public void saveAll(Country country, Map<Integer, Set<LocalDate>> entries) {
    database.write(connection -> {
      for (Map.Entry<Integer, Set<LocalDate>> entry : entries.entrySet()) {
        try (PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO holiday_years(country,year) VALUES(?,?)")) {
          statement.setString(1, country.name());
          statement.setInt(2, entry.getKey());
          statement.executeUpdate();
        }
        for (LocalDate date : entry.getValue()) {
          if (date.getYear() != entry.getKey()) {
            throw new SQLException("Holiday year mismatch");
          }
          try (PreparedStatement statement = connection.prepareStatement(
              "INSERT INTO holiday_dates(country,year,date) VALUES(?,?,?)")) {
            statement.setString(1, country.name());
            statement.setInt(2, entry.getKey());
            statement.setString(3, date.toString());
            statement.executeUpdate();
          }
        }
      }
      return null;
    });
  }
}
