# RAG Advanced Patterns

Important production techniques:

- Hybrid retrieval (semantic + keyword/BM25)
- Re-ranking in second stage
- Query expansion (multi-query, HyDE-like variants)
- Metadata filters (category/source)
- Groundedness via citations
- Evaluation using precision/recall/MRR and faithfulness checks

Common failure modes:
- chunk size too small: context loss
- chunk size too large: noisy retrieval
- poor embedding model selection

Start small, evaluate continuously, tune chunking and topK.
