from __future__ import annotations

# Keep ../../db-models.md synchronized with every change to this file.

from datetime import datetime
from typing import Optional

from sqlalchemy import (
    Boolean,
    DateTime,
    ForeignKey,
    Index,
    Integer,
    String,
    Text,
    UniqueConstraint,
    func,
    true,
)
from sqlalchemy.orm import Mapped, mapped_column, relationship

from .database import Base


class User(Base):
    """An account. Only progress is per-user; WordBook content stays global."""

    __tablename__ = "users"
    __table_args__ = (
        UniqueConstraint("username_normalized", name="uq_users_username_normalized"),
        UniqueConstraint("email", name="uq_users_email"),
        UniqueConstraint("phone", name="uq_users_phone"),
    )

    id: Mapped[int] = mapped_column(Integer, primary_key=True)
    username: Mapped[str] = mapped_column(String(32), nullable=False)
    username_normalized: Mapped[str] = mapped_column(String(32), nullable=False)
    password_hash: Mapped[str] = mapped_column(String(255), nullable=False)
    email: Mapped[Optional[str]] = mapped_column(String(255))
    phone: Mapped[Optional[str]] = mapped_column(String(32))
    avatar_object_key: Mapped[Optional[str]] = mapped_column(String(1024))
    is_active: Mapped[bool] = mapped_column(
        Boolean, server_default=true(), nullable=False
    )
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), server_default=func.now(), nullable=False
    )
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        server_default=func.now(),
        onupdate=func.now(),
        nullable=False,
    )


class WordBook(Base):
    __tablename__ = "word_books"

    id: Mapped[int] = mapped_column(Integer, primary_key=True)
    name: Mapped[str] = mapped_column(String(255), nullable=False)
    description: Mapped[Optional[str]] = mapped_column(Text)
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), server_default=func.now(), nullable=False
    )
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        server_default=func.now(),
        onupdate=func.now(),
        nullable=False,
    )

    entries: Mapped[list[WordBookEntry]] = relationship(
        back_populates="word_book",
        cascade="all, delete-orphan",
        passive_deletes=True,
    )


class Word(Base):
    __tablename__ = "words"
    __table_args__ = (
        UniqueConstraint(
            "language_code",
            "normalized_text",
            name="uq_words_language_normalized_text",
        ),
    )

    id: Mapped[int] = mapped_column(Integer, primary_key=True)
    text: Mapped[str] = mapped_column(String(255), nullable=False)
    normalized_text: Mapped[str] = mapped_column(String(255), nullable=False)
    language_code: Mapped[str] = mapped_column(String(16), nullable=False)
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), server_default=func.now(), nullable=False
    )
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        server_default=func.now(),
        onupdate=func.now(),
        nullable=False,
    )

    senses: Mapped[list[Sense]] = relationship(
        back_populates="word",
        cascade="all, delete-orphan",
        passive_deletes=True,
    )
    book_entries: Mapped[list[WordBookEntry]] = relationship(
        back_populates="word",
        passive_deletes=True,
    )


class Sense(Base):
    __tablename__ = "senses"
    __table_args__ = (
        Index("ix_senses_word_position", "word_id", "position"),
    )

    id: Mapped[int] = mapped_column(Integer, primary_key=True)
    word_id: Mapped[int] = mapped_column(
        ForeignKey("words.id", ondelete="CASCADE"),
        nullable=False,
    )
    definition: Mapped[str] = mapped_column(Text, nullable=False)
    phonetic: Mapped[str] = mapped_column(String(255), nullable=False)
    part_of_speech: Mapped[Optional[str]] = mapped_column(String(64))
    example: Mapped[Optional[str]] = mapped_column(Text)
    position: Mapped[int] = mapped_column(Integer, default=0, nullable=False)
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), server_default=func.now(), nullable=False
    )
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        server_default=func.now(),
        onupdate=func.now(),
        nullable=False,
    )

    word: Mapped[Word] = relationship(back_populates="senses")
    entry_links: Mapped[list[WordBookEntrySense]] = relationship(
        back_populates="sense",
        cascade="all, delete-orphan",
        passive_deletes=True,
    )
    object_keys: Mapped[list[SenseObjectKey]] = relationship(
        back_populates="sense",
        cascade="all, delete-orphan",
        passive_deletes=True,
    )


class WordBookEntry(Base):
    __tablename__ = "word_book_entries"
    __table_args__ = (
        UniqueConstraint(
            "word_book_id",
            "word_id",
            name="uq_word_book_entries_book_word",
        ),
        Index(
            "ix_word_book_entries_book_position",
            "word_book_id",
            "position",
        ),
    )

    id: Mapped[int] = mapped_column(Integer, primary_key=True)
    word_book_id: Mapped[int] = mapped_column(
        ForeignKey("word_books.id", ondelete="CASCADE"),
        nullable=False,
    )
    word_id: Mapped[int] = mapped_column(
        ForeignKey("words.id", ondelete="CASCADE"),
        nullable=False,
    )
    learning_definition: Mapped[str] = mapped_column(Text, nullable=False)
    position: Mapped[int] = mapped_column(Integer, default=0, nullable=False)
    note: Mapped[Optional[str]] = mapped_column(Text)
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), server_default=func.now(), nullable=False
    )
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True),
        server_default=func.now(),
        onupdate=func.now(),
        nullable=False,
    )

    word_book: Mapped[WordBook] = relationship(back_populates="entries")
    word: Mapped[Word] = relationship(back_populates="book_entries")
    sense_links: Mapped[list[WordBookEntrySense]] = relationship(
        back_populates="entry",
        cascade="all, delete-orphan",
        passive_deletes=True,
    )


class WordBookEntrySense(Base):
    __tablename__ = "word_book_entry_senses"
    __table_args__ = (
        Index(
            "ix_word_book_entry_senses_entry_position",
            "entry_id",
            "position",
        ),
    )

    entry_id: Mapped[int] = mapped_column(
        ForeignKey("word_book_entries.id", ondelete="CASCADE"),
        primary_key=True,
    )
    sense_id: Mapped[int] = mapped_column(
        ForeignKey("senses.id", ondelete="CASCADE"),
        primary_key=True,
    )
    position: Mapped[int] = mapped_column(Integer, default=0, nullable=False)
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), server_default=func.now(), nullable=False
    )

    entry: Mapped[WordBookEntry] = relationship(back_populates="sense_links")
    sense: Mapped[Sense] = relationship(back_populates="entry_links")


class SenseObjectKey(Base):
    __tablename__ = "sense_object_keys"
    __table_args__ = (
        Index("ix_sense_object_keys_sense_position", "sense_id", "position"),
    )

    id: Mapped[int] = mapped_column(Integer, primary_key=True)
    sense_id: Mapped[int] = mapped_column(
        ForeignKey("senses.id", ondelete="CASCADE"),
        nullable=False,
    )
    object_key: Mapped[str] = mapped_column(String(1024), unique=True, nullable=False)
    object_type: Mapped[str] = mapped_column(String(32), nullable=False)
    mime_type: Mapped[Optional[str]] = mapped_column(String(127))
    position: Mapped[int] = mapped_column(Integer, default=0, nullable=False)
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), server_default=func.now(), nullable=False
    )

    sense: Mapped[Sense] = relationship(back_populates="object_keys")
