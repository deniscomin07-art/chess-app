package com.komintsev.chess.ui.author

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.komintsev.chess.R
import com.komintsev.chess.databinding.ActivityAuthorBinding

/** Экран «Об авторе»: аватар, текст о проекте и кнопка «Назад». */
class AuthorActivity : AppCompatActivity() {

    // [Требование 1] ViewBinding через backing property
    private var _binding: ActivityAuthorBinding? = null
    private val binding get() = _binding!!

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        _binding = ActivityAuthorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Обрезаем аватар/фото по кругу (XML-атрибут clipToOutline доступен только с API 31, поэтому в коде)
        binding.imageAvatar.clipToOutline = true

        // [Требование 10] Текст из strings.xml, в него подставляется ФИО руководителя (supervisor_name)
        binding.textAuthorInfo.text = getString(R.string.author_info, getString(R.string.supervisor_name))

        // [Требование 10] Кнопка «Назад» закрывает экран и возвращает на главный
        binding.buttonBack.setOnClickListener { finish() }
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }
}
