# RAG Basics

Retrieval-Augmented Generation (RAG) follows a pipeline:
Query -> Retrieve -> Rank -> Assemble -> Generate.

Core indexing stages:
1. Document loading
2. Chunking (with overlap)
3. Embedding
4. Vector storage

Why RAG:
- better factual grounding
- lower cost than full fine-tuning
- domain-specific answers with up-to-date data
