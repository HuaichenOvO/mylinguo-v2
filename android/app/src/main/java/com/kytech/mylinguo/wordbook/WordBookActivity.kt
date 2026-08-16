package com.kytech.mylinguo.wordbook

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentContainerView
import androidx.fragment.app.commit
import com.kytech.mylinguo.R
import com.kytech.mylinguo.wordbook.data.Word
import com.kytech.mylinguo.wordbook.data.WordBook
import com.kytech.mylinguo.wordbook.ui.pages.booklist.WordBookListFragment
import com.kytech.mylinguo.wordbook.ui.pages.detail.WordDetailFragment
import com.kytech.mylinguo.wordbook.ui.pages.wordlist.WordListFragment

class WordBookActivity : FragmentActivity(), WordBookNavigator {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContentView(
            FragmentContainerView(this).apply {
                id = R.id.word_book_fragment_container
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
            },
        )

        if (savedInstanceState == null) {
            supportFragmentManager.commit {
                setReorderingAllowed(true)
                add(R.id.word_book_fragment_container, WordBookListFragment())
            }
        }
    }

    override fun openWordList(book: WordBook) {
        supportFragmentManager.commit {
            setReorderingAllowed(true)
            replace(
                R.id.word_book_fragment_container,
                WordListFragment.newInstance(book.id, book.name),
            )
            addToBackStack("word-book:${book.id}")
        }
    }

    override fun openWordDetail(word: Word) {
        supportFragmentManager.commit {
            setReorderingAllowed(true)
            replace(
                R.id.word_book_fragment_container,
                WordDetailFragment.newInstance(word.id, word.text),
            )
            addToBackStack("word:${word.id}")
        }
    }

    companion object {
        fun newIntent(context: Context): Intent =
            Intent(context, WordBookActivity::class.java)
    }
}
