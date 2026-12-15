package com.trustdesk.repository;

public interface KbDocumentSearchRow {

    String getDocId();

    String getTitle();

    String getContent();

    double getScore();
}
