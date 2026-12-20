# ADR-005: Document storage behind a port; store file first, then commit metadata

**Status:** accepted

## Context
An upload touches two systems (file store and DB) that cannot share a transaction.

## Decision
`DocumentStorage` is an interface; local disk is the implementation. Upload order: validate -> write file (temp file + atomic move) ->
commit metadata and audit event in a DB transaction -> if the DB step fails, delete the file.
The worst case (crash between steps) is an orphaned file, never a metadata row that points at nothing.
Server-generated UUID keys prevent path traversal. File names are sanitised, an allow-list restricts types, and
downloads use `Content-Disposition: attachment` plus `nosniff`.

## Consequences
Content type is taken from the client header, not sniffed (known gap). Local disk is single-node; S3/Blob would implement the same port.
