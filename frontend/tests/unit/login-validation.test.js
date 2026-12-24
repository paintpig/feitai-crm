import { defineComponent, h } from 'vue'
import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'

const replace = vi.fn()
const login = vi.fn()
const messageError = vi.fn()

vi.mock('vue-router', () => ({
  useRoute: () => ({ query: {} }),
  useRouter: () => ({ replace }),
}))

vi.mock('../../src/auth', () => ({ login }))

vi.mock('element-plus', () => ({
  ElMessage: {
    success: vi.fn(),
    error: messageError,
  },
}))

const formValidate = vi.fn()

const ElFormStub = defineComponent({
  name: 'ElForm',
  setup(_props, { expose, slots }) {
    expose({ validate: formValidate })
    return () => h('form', slots.default?.())
  },
})

const ElFormItemStub = defineComponent({
  name: 'ElFormItem',
  setup(_props, { slots }) {
    return () => h('div', slots.default?.())
  },
})

const ElInputStub = defineComponent({
  name: 'ElInput',
  inheritAttrs: false,
  props: { modelValue: String },
  emits: ['update:modelValue'],
  setup(props, { emit }) {
    return () =>
      h('input', {
        value: props.modelValue,
        onInput: (event) => emit('update:modelValue', event.target.value),
      })
  },
})

const ElButtonStub = defineComponent({
  name: 'ElButton',
  setup(_props, { slots }) {
    return () => h('button', { type: 'button' }, slots.default?.())
  },
})

describe('LoginView validation', () => {
  beforeEach(() => {
    formValidate.mockReset()
    login.mockReset()
    messageError.mockReset()
    replace.mockReset()
  })

  it('does not create an unhandled rejection when an empty form is submitted', async () => {
    formValidate.mockRejectedValue(new Error('validation failed'))
    const LoginView = (await import('../../src/views/LoginView.vue')).default
    const wrapper = mount(LoginView, {
      global: {
        stubs: {
          ElForm: ElFormStub,
          ElFormItem: ElFormItemStub,
          ElInput: ElInputStub,
          ElButton: ElButtonStub,
        },
      },
    })

    await wrapper.get('button').trigger('click')
    await flushPromises()

    expect(formValidate).toHaveBeenCalledOnce()
    expect(login).not.toHaveBeenCalled()
    expect(messageError).not.toHaveBeenCalled()
    expect(replace).not.toHaveBeenCalled()
  })
})
