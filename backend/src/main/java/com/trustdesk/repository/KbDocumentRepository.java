package com.trustdesk.repository;

import java.util.List;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.trustdesk.domain.KbDocument;

public interface KbDocumentRepository extends JpaRepository<KbDocument, String> {

    @Query(value = """
            select doc_id as "docId",
                   title as "title",
                   content as "content",
                   ts_rank(search_vector, websearch_to_tsquery('english', :queryText)) as "score"
            from kb_documents
            where search_vector @@ websearch_to_tsquery('english', :queryText)
            order by "score" desc, doc_id
            limit :candidateLimit
            """, nativeQuery = true)
    List<KbDocumentSearchRow> searchFullText(@Param("queryText") String queryText,
                                             @Param("candidateLimit") int candidateLimit);

    @Query(value = """
            select doc_id as "docId",
                   title as "title",
                   content as "content",
                   1 - (embedding <=> cast(:embedding as vector)) as "score"
            from kb_documents
            where embedding is not null
            order by embedding <=> cast(:embedding as vector), doc_id
            limit :candidateLimit
            """, nativeQuery = true)
    List<KbDocumentSearchRow> searchVector(@Param("embedding") String embedding,
                                           @Param("candidateLimit") int candidateLimit);

    @Query(value = "select exists(select 1 from kb_documents where doc_id = :docId and embedding is not null)",
            nativeQuery = true)
    boolean hasEmbedding(@Param("docId") String docId);

    @Modifying
    @Query(value = """
            update kb_documents
            set embedding = cast(:embedding as vector), updated_at = now()
            where doc_id = :docId
            """, nativeQuery = true)
    int updateEmbedding(@Param("docId") String docId, @Param("embedding") String embedding);

    @Modifying
    @Query(value = """
            update kb_documents
            set embedding = null, updated_at = now()
            where doc_id = :docId
            """, nativeQuery = true)
    int clearEmbedding(@Param("docId") String docId);
}
