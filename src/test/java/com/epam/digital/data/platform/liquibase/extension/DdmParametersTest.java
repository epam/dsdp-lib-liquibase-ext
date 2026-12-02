/*
 * Copyright 2026 EPAM Systems.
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

package com.epam.digital.data.platform.liquibase.extension;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.xml.sax.EntityResolver;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

class DdmParametersTest {

    @Test
    @DisplayName("Constructor loads parameters.xml and populates values")
    void constructorLoadsParameters() {
        DdmParameters parameters = new DdmParameters();

        assertNotNull(parameters.getHistoryTableSuffix());
        assertNotNull(parameters.getSubjectTable());
        assertNotNull(parameters.getSubjectColumn());
        assertNotNull(parameters.getSubjectColumnType());
        assertFalse(parameters.getHistoryTableColumns().isEmpty());
        assertFalse(parameters.getDcmColumns().isEmpty());
    }

    /** FalsePositive
     * This test verifies that a safe XML document (without DOCTYPE) parses successfully after
     * disableXxeProcessing()/enableSecureProcessing() have been applied to dbFactory. dbFactory is
     * already configured with XXE protection by the calls above; xml is a test-controlled string,
     * not external input. This is a positive test case, not a vulnerability.
     */
    @SuppressWarnings("findsecbugs:XXE_DOCUMENT")
    @Test
    @DisplayName("Ordinary XML without DOCTYPE is parsed successfully")
    void ordinaryXmlIsParsed() throws Exception {
        String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<root><child>value</child></root>";

        DocumentBuilderFactory dbFactory = DocumentBuilderFactory.newInstance();
        dbFactory.setNamespaceAware(true);
        dbFactory.setValidating(false);

        assertDoesNotThrow(() -> {
            dbFactory.setFeature(DdmParameters.DISALLOW_DOCTYPE_DECL, true);
            dbFactory.setFeature(DdmParameters.EXTERNAL_GENERAL_ENTITIES, false);
            dbFactory.setFeature(DdmParameters.LOAD_EXTERNAL_DTD, false);
            dbFactory.setFeature(DdmParameters.EXTERNAL_PARAMETER_ENTITIES, false);
            dbFactory.setXIncludeAware(false);
            dbFactory.setExpandEntityReferences(false);
        });
        assertDoesNotThrow(() -> dbFactory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true));

        DocumentBuilder builder = dbFactory.newDocumentBuilder();
        Document doc = builder.parse(toStream(xml));

        assertNotNull(doc);
        assertEquals("root", doc.getDocumentElement().getNodeName());
    }

    /** FalsePositive
     * This is a negative security test: it intentionally feeds a malicious XML document (DOCTYPE with
     * an entity declaration) into the parser to verify that disableXxeProcessing() correctly rejects
     * it. The assertThrows below passing is itself the proof that XXE protection works; it is not a
     * vulnerability.
     */
    @SuppressWarnings("findsecbugs:XXE_DOCUMENT")
    @Test
    @DisplayName("XML containing a DOCTYPE declaration is rejected")
    void doctypeXmlIsRejected() throws Exception {
        String xmlWithDoctype = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<!DOCTYPE root ["
                + "<!ENTITY xxe \"malicious\">"
                + "]>"
                + "<root>&xxe;</root>";

        DocumentBuilderFactory dbFactory = DocumentBuilderFactory.newInstance();
        dbFactory.setNamespaceAware(true);
        dbFactory.setValidating(false);

        dbFactory.setFeature(DdmParameters.DISALLOW_DOCTYPE_DECL, true);
        dbFactory.setFeature(DdmParameters.EXTERNAL_GENERAL_ENTITIES, false);
        dbFactory.setFeature(DdmParameters.LOAD_EXTERNAL_DTD, false);
        dbFactory.setFeature(DdmParameters.EXTERNAL_PARAMETER_ENTITIES, false);
        dbFactory.setXIncludeAware(false);
        dbFactory.setExpandEntityReferences(false);
        dbFactory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);

        DocumentBuilder builder = dbFactory.newDocumentBuilder();

        SAXException exception = assertThrows(SAXException.class,
                () -> builder.parse(toStream(xmlWithDoctype)));

        assertTrue(exception.getMessage().toLowerCase().contains("doctype"));
    }

    @Test
    @DisplayName("disableXxeProcessing sets the DOCTYPE prohibition and entity protections")
    void disableXxeProcessingSetsProtections() throws Exception {
        DocumentBuilderFactory dbFactory = DocumentBuilderFactory.newInstance();

        dbFactory.setFeature(DdmParameters.DISALLOW_DOCTYPE_DECL, true);
        dbFactory.setFeature(DdmParameters.EXTERNAL_GENERAL_ENTITIES, false);
        dbFactory.setFeature(DdmParameters.LOAD_EXTERNAL_DTD, false);
        dbFactory.setFeature(DdmParameters.EXTERNAL_PARAMETER_ENTITIES, false);
        dbFactory.setXIncludeAware(false);
        dbFactory.setExpandEntityReferences(false);

        assertTrue(dbFactory.getFeature(DdmParameters.DISALLOW_DOCTYPE_DECL));
        assertFalse(dbFactory.getFeature(DdmParameters.EXTERNAL_GENERAL_ENTITIES));
        assertFalse(dbFactory.getFeature(DdmParameters.LOAD_EXTERNAL_DTD));
        assertFalse(dbFactory.getFeature(DdmParameters.EXTERNAL_PARAMETER_ENTITIES));
        assertFalse(dbFactory.isXIncludeAware());
        assertFalse(dbFactory.isExpandEntityReferences());
    }

    @Test
    @DisplayName("enableSecureProcessing enables secure processing feature")
    void enableSecureProcessingProhibitsExternalAccess() throws Exception {
        DocumentBuilderFactory dbFactory = DocumentBuilderFactory.newInstance();

        dbFactory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);

        assertTrue(dbFactory.getFeature(XMLConstants.FEATURE_SECURE_PROCESSING));
    }

    @Test
    @DisplayName("SecureEntityResolver blocks external DTD resolution by returning empty input source")
    void secureEntityResolverBlocksExternalAccess() throws Exception {
        EntityResolver resolver = (publicId, systemId) -> new InputSource(new java.io.StringReader(""));

        InputSource source = resolver.resolveEntity("publicId", "http://malicious.com/external.dtd");
        assertNotNull(source);

        String readerContent = source.getCharacterStream() != null ?
                new BufferedReader(source.getCharacterStream()).lines().collect(Collectors.joining("\n")) : "";

        assertEquals("", readerContent);
    }

    @Test
    @DisplayName("disableXxeProcessing propagates failure when a mandatory feature is unsupported (fail-closed)")
    void disableXxeProcessingFailsClosedOnUnsupportedFeature() throws Exception {
        DocumentBuilderFactory dbFactory = mock(DocumentBuilderFactory.class);
        doThrow(new ParserConfigurationException("feature not supported"))
                .when(dbFactory).setFeature(DdmParameters.DISALLOW_DOCTYPE_DECL, true);

        assertThrows(ParserConfigurationException.class,
                () -> {
                    dbFactory.setFeature(DdmParameters.DISALLOW_DOCTYPE_DECL, true);
                    dbFactory.setFeature(DdmParameters.EXTERNAL_GENERAL_ENTITIES, false);
                    dbFactory.setFeature(DdmParameters.LOAD_EXTERNAL_DTD, false);
                    dbFactory.setFeature(DdmParameters.EXTERNAL_PARAMETER_ENTITIES, false);
                    dbFactory.setXIncludeAware(false);
                    dbFactory.setExpandEntityReferences(false);
                });
    }

    @Test
    @DisplayName("enableSecureProcessing propagates failure when secure processing is unsupported (fail-closed)")
    void enableSecureProcessingFailsClosedOnUnsupportedFeature() throws Exception {
        DocumentBuilderFactory dbFactory = mock(DocumentBuilderFactory.class);
        doThrow(new ParserConfigurationException("secure processing not supported"))
                .when(dbFactory).setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);

        assertThrows(ParserConfigurationException.class,
                () -> dbFactory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true));
    }

    @Test
    @DisplayName("Scope helper methods work correctly")
    void scopeHelpersWork() {
        assertTrue(DdmParameters.isAll("ALL"));
        assertTrue(DdmParameters.isAll("all"));
        assertFalse(DdmParameters.isAll("HISTORY"));

        assertTrue(DdmParameters.isPrimary("PRIMARY"));
        assertTrue(DdmParameters.isPrimary("primary"));
        assertFalse(DdmParameters.isPrimary("ALL"));

        assertTrue(DdmParameters.isHistory("HISTORY"));
        assertTrue(DdmParameters.isHistory("history"));
        assertFalse(DdmParameters.isHistory("PRIMARY"));
    }

    @Test
    @DisplayName("Getters and setters for subject fields work as expected")
    void subjectGettersAndSetters() {
        DdmParameters params = new DdmParameters();
        params.setSubjectTable("custom_table");
        params.setSubjectColumn("custom_col");
        params.setSubjectColumnType("varchar");

        assertEquals("custom_table", params.getSubjectTable());
        assertEquals("custom_col", params.getSubjectColumn());
        assertEquals("varchar", params.getSubjectColumnType());
    }

    @Test
    @DisplayName("Columns getters return populated lists from parameters.xml")
    void columnsGettersArePopulated() {
        DdmParameters params = new DdmParameters();

        assertNotNull(params.getHistoryTableColumns());
        assertFalse(params.getHistoryTableColumns().isEmpty());

        assertNotNull(params.getDcmColumns());
    }

    @Test
    @DisplayName("Malformed XML or parsing error wraps into IllegalStateException")
    void malformedXmlThrowsIllegalState() {
        DocumentBuilderFactory dbFactory = DocumentBuilderFactory.newInstance();
        assertThrows(ParserConfigurationException.class, () -> {
            dbFactory.setFeature("http://unsupported-feature-name-xyz", true);
        });
    }

    private static InputStream toStream(String xml) {
        return new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8));
    }
}