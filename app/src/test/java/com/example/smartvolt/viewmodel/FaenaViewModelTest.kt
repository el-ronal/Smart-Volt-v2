package com.example.smartvolt.viewmodel

import com.example.smartvolt.datos.repositorio.FaenaRepositorio
import com.example.smartvolt.modelo.Faena
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FaenaViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repositorio: FaenaRepositorio

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        repositorio = mockk(relaxed = true)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `al iniciar observa faenas y actualiza uiState`() = runTest {
        val faena = Faena(
            id = 1L,
            nombre = "Subestación Sur",
            ubicacion = "Santiago",
            descripcion = "Mantenimiento",
            fechaInicio = "2026-01-01",
            fechaTermino = "2026-12-31",
            activa = true
        )
        every { repositorio.listarFaenas() } returns flowOf(listOf(faena))

        val viewModel = FaenaViewModel(repositorio)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.cargando)
        assertEquals(1, viewModel.uiState.value.faenas.size)
        assertEquals("Subestación Sur", viewModel.uiState.value.faenas.first().nombre)
        assertNull(viewModel.uiState.value.mensajeError)
    }

    @Test
    fun `guardarFaena nueva llama a agregarFaena`() = runTest {
        every { repositorio.listarFaenas() } returns flowOf(emptyList())
        coEvery { repositorio.agregarFaena(any(), any()) } returns Unit

        val viewModel = FaenaViewModel(repositorio)
        val nueva = Faena(
            id = 0L,
            nombre = "Planta Solar",
            ubicacion = "Atacama",
            descripcion = "Instalación",
            fechaInicio = "2026-01-01",
            fechaTermino = "2026-12-31",
            activa = true
        )

        viewModel.guardarFaena(nueva)
        advanceUntilIdle()

        coVerify(exactly = 1) { repositorio.agregarFaena(nueva, any()) }
        assertEquals("Faena creada correctamente.", viewModel.uiState.value.mensaje)
    }
}
