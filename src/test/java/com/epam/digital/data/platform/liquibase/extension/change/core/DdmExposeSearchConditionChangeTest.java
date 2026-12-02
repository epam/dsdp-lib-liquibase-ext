/*
 * Copyright 2021 EPAM Systems.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.epam.digital.data.platform.liquibase.extension.change.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

import liquibase.changelog.ChangeLogParameters;
import liquibase.changelog.ChangeSet;
import liquibase.changelog.DatabaseChangeLog;
import liquibase.database.core.MockDatabase;
import liquibase.database.jvm.JdbcConnection;
import liquibase.exception.DatabaseException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DdmExposeSearchConditionChangeTest {

    private static final String SEARCH_CONDITION_NAME = "searchConditionName";

    private DatabaseChangeLog changeLog;
    private ChangeSet changeSet;
    private DdmExposeSearchConditionChange change;

    @BeforeEach
    void setUp() {
        changeLog = new DatabaseChangeLog("path");
        changeLog.setChangeLogParameters(new ChangeLogParameters());

        changeSet = new ChangeSet("id1", "author1", false, false, "filePath1", "contextList1", "dbmsList1", changeLog);

        change = new DdmExposeSearchConditionChange();
        change.setName(SEARCH_CONDITION_NAME);
        change.setChangeSet(changeSet);
    }

    @Test
    @DisplayName("Should not query database and return no errors when search condition exists in changelog")
    void shouldNotFailWhenSearchConditionExistsInChangeLog() {
        ChangeSet createChangeSet = new ChangeSet("id2", "author2", false, false, "filePath2", "contextList2", "dbmsList2", changeLog);
        DdmCreateSearchConditionChange createChange = new DdmCreateSearchConditionChange();
        createChange.setName(SEARCH_CONDITION_NAME);
        createChangeSet.addChange(createChange);
        changeLog.addChangeSet(createChangeSet);

        List<String> errorMessages = change.validate(new MockDatabase()).getErrorMessages();

        assertEquals(0, errorMessages.size());
    }

    @Test
    @DisplayName("Should return no errors when connection is not a JdbcConnection")
    void shouldNotFailWhenConnectionIsNotJdbc() {
        List<String> errorMessages = change.validate(new MockDatabase()).getErrorMessages();

        assertEquals(0, errorMessages.size());
    }

    @Test
    @DisplayName("Should return no errors when search condition exists in metadata table")
    void shouldNotFailWhenSearchConditionExistsInMetadataTable() throws SQLException, DatabaseException {
        MockDatabase database = new MockDatabase();
        database.setConnection(mockJdbcConnection(true));

        List<String> errorMessages = change.validate(database).getErrorMessages();

        assertEquals(0, errorMessages.size());
    }

    @Test
    @DisplayName("Should return an error when search condition does not exist in metadata table")
    void shouldFailWhenSearchConditionDoesNotExistInMetadataTable() throws SQLException, DatabaseException {
        MockDatabase database = new MockDatabase();
        database.setConnection(mockJdbcConnection(false));

        List<String> errorMessages = change.validate(database).getErrorMessages();

        assertEquals(1, errorMessages.size());
        assertEquals("Search Condition '" + SEARCH_CONDITION_NAME + "' does not exist", errorMessages.get(0));
    }

    @Test
    @DisplayName("Should return no errors when checking the metadata table throws an exception")
    void shouldNotFailWhenMetadataCheckThrowsException() throws SQLException, DatabaseException {
        JdbcConnection connection = mock(JdbcConnection.class);
        when(connection.prepareStatement(any())).thenThrow(new DatabaseException("connection error"));

        MockDatabase database = new MockDatabase();
        database.setConnection(connection);

        List<String> errorMessages = change.validate(database).getErrorMessages();

        assertEquals(0, errorMessages.size());
    }

    private JdbcConnection mockJdbcConnection(boolean searchConditionFound) throws SQLException, DatabaseException {
        JdbcConnection connection = mock(JdbcConnection.class);
        PreparedStatement preparedStatement = mock(PreparedStatement.class);
        ResultSet resultSet = mock(ResultSet.class);

        when(connection.prepareStatement(any())).thenReturn(preparedStatement);
        when(preparedStatement.executeQuery()).thenReturn(resultSet);
        when(resultSet.next()).thenReturn(searchConditionFound);

        return connection;
    }
}
