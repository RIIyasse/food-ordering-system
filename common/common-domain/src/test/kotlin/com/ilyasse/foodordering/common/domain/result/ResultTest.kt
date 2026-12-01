package com.ilyasse.foodordering.common.domain.result

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class ResultTest {

    private val ok: Result<Int, String> = Result.Ok(2)
    private val err: Result<Int, String> = Result.Err("boom")

    @Test
    fun `fold runs the branch of the outcome`() {
        assertThat(ok.fold(onOk = { "value $it" }, onErr = { "error $it" })).isEqualTo("value 2")
        assertThat(err.fold(onOk = { "value $it" }, onErr = { "error $it" })).isEqualTo("error boom")
    }

    @Test
    fun `map transforms a value and leaves an error unchanged`() {
        assertThat(ok.map { it * 10 }).isEqualTo(Result.Ok(20))
        assertThat(err.map { it * 10 }).isEqualTo(Result.Err("boom"))
    }
}
